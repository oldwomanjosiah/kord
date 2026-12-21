package com.oldwomanjosiah.kord.internal

import com.oldwomanjosiah.kord.MutableKord
import com.oldwomanjosiah.kord.Position
import com.oldwomanjosiah.kord.SourceMap
import com.oldwomanjosiah.kord.TrackedKord
import com.oldwomanjosiah.kord.kordOf
import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.bind
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.checkAll
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

/**
 * Keeping a kord in sync with an editor, in the way an LSP server handles `textDocument/didChange`: each notification
 * has several changes, and the positions in each one refer to the text left by the change before it.
 */
class LspSyncTest {
    /** `TextDocumentContentChangeEvent`. The whole document is replaced when there is no [range]. */
    private data class Change(val range: Pair<Position, Position>?, val text: String)

    private fun MutableKord.apply(change: Change) {
        val range = when (change.range) {
            null -> 0..<length
            else -> positionToIndexClamped(change.range.first)..<positionToIndexClamped(change.range.second)
        }

        replace(range, change.text)
    }

    private fun TrackedKord.didChange(vararg changes: Change): Pair<SourceMap, TrackedKord> =
        edit { changes.forEach { apply(it) } }

    private fun change(startLine: Int, startColumn: Int, endLine: Int, endColumn: Int, text: String) =
        Change(Position(startLine, startColumn) to Position(endLine, endColumn), text)

    /**
     * ```
     * source  fun a() {\r\n
     *             ^               rename to `main`
     *         }\r\n
     *
     * step 1  fun main() {\r\n
     *                     |       type a new line
     *         }\r\n
     *
     * result  fun main() {\r\n
     *           b()\r\n
     *         }\r\n
     * ```
     */
    @Test
    fun `changes in one notification build on each other`() {
        val (map, result) = kordOf("fun a() {\r\n}\r\n").track().didChange(
            change(0, 4, 0, 5, "main"),
            change(0, 12, 0, 12, "\r\n  b()"),
        )

        assertKordMatches(result, "fun main() {\r\n  b()\r\n}\r\n")
        result.lines(0..2).map { it.contents } shouldBe listOf("fun main() {", "  b()", "}")

        // A diagnostic on the closing brace moves down with it
        val brace = map.remapIndex(map.sourceKord.positionToIndex(Position(1, 0)))
        map.resultKord.indexToPosition(brace) shouldBe Position(2, 0)
    }

    @Test
    fun `columns past the end of a line stay on that line`() {
        val (_, result) = kordOf("ab\r\ncd").track().didChange(change(0, 1, 0, 100, "X"))
        assertKordMatches(result, "aX\r\ncd")
    }

    @Test
    fun `whole document can be replaced with or without a range`() {
        val source = kordOf("ab\ncd\n").track()

        assertKordMatches(source.didChange(Change(null, "new")).second, "new")
        // One line further than there is
        assertKordMatches(source.didChange(change(0, 0, 3, 0, "new")).second, "new")
    }

    @Test
    fun `columns count UTF-16 units`() {
        val (_, result) = kordOf("\uD83D\uDE00b").track().didChange(change(0, 2, 0, 3, "X"))
        assertKordMatches(result, "\uD83D\uDE00X")
    }

    /** Applies a change to a string, using only the reference line lookup. */
    private fun String.applyRef(change: Change): String {
        val (start, end) = change.range ?: return change.text
        val lines = refLines()
        fun Position.index() = lines[line].let { minOf(it.first + column, it.last) }

        return substring(0, start.index()) + change.text + substring(end.index())
    }

    @Test
    fun `random notifications stay in sync with the editor`() = runTest {
        val number = Arb.int(0..Int.MAX_VALUE)
        val edit = Arb.bind(number, number, number, number, chunkOf(crlfChars, 0..8)) { l1, c1, l2, c2, text ->
            listOf(l1, c1, l2, c2) to text
        }

        checkAll(chunkOf(crlfChars, 0..40), Arb.list(Arb.list(edit, 0..4), 1..5)) { initial, notifications ->
            var editor = initial
            var server = kordOf(initial).track()

            for (notification in notifications) {
                val changes = notification.map { (seeds, text) ->
                    val lines = editor.refLines()

                    // Up to 2 columns past the end of the line
                    fun position(lineSeed: Int, columnSeed: Int): Position {
                        val line = lineSeed % lines.size
                        return Position(line, columnSeed % (lines[line].last - lines[line].first + 3))
                    }

                    val (start, end) = listOf(position(seeds[0], seeds[1]), position(seeds[2], seeds[3]))
                        .sortedWith(compareBy({ it.line }, { it.column }))

                    Change(start to end, text).also { editor = editor.applyRef(it) }
                }

                val before = server
                val (map, after) = server.didChange(*changes.toTypedArray())

                withClue("after $changes on ${before.toString().debug()}") {
                    assertKordMatches(after, editor)
                    (map.sourceKord == before) shouldBe true
                    (map.resultKord == after) shouldBe true
                }

                server = after
            }
        }
    }
}
