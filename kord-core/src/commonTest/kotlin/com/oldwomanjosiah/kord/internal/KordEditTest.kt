package com.oldwomanjosiah.kord.internal

import com.oldwomanjosiah.kord.EditableKord
import com.oldwomanjosiah.kord.MutableKord
import com.oldwomanjosiah.kord.Position
import com.oldwomanjosiah.kord.kordOf
import io.kotest.assertions.assertSoftly
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.list
import io.kotest.property.checkAll
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

/** [EditableKord.edit]: several edits in one block, and the source maps from doing so on a tracked kord. */
class KordEditTest {
    @Test
    fun `an empty block is a no-op`() {
        assertKordMatches(kordOf("ab", "cd", "ef").edit { }, "abcdef")
    }

    @Test
    fun `edits in one block apply in order`() {
        val result = kordOf("abcdef").edit {
            insert(1, "X")      // "aXbcdef"
            remove(3..3)        // "aXbdef"
            replace(4..4, "YZ") // "aXbdYZf"
            insert("!")
        }

        assertKordMatches(result, "aXbdYZf!")
    }

    @Test
    fun `the block sees its own edits`() {
        kordOf("ab\ncd").edit {
            insert(0, "X\n")

            assertKordMatches(this, "X\nab\ncd")
            this[3] shouldBe 'b'
            subSequence(2, 4).toString() shouldBe "ab"
            chunks(2..3).joinToString("") { it.contents } shouldBe "ab"
            positionToIndex(Position(2, 1)) shouldBe 6
            indexToPosition(6) shouldBe Position(2, 1)
        }
    }

    @Test
    fun `edit does not modify the original`() {
        val k = kordOf("abcdef")
        k.edit { remove(0..3) }
        assertKordMatches(k, "abcdef")
    }

    @Test
    fun `edits out of range throw`() {
        assertSoftly {
            shouldThrow<IndexOutOfBoundsException> { kordOf("abc").edit { insert(-1, "X") } }
            shouldThrow<IndexOutOfBoundsException> { kordOf("abc").edit { insert(4, "X") } }
            // Only in range before the first edit
            shouldThrow<IndexOutOfBoundsException> { kordOf("abc").edit { remove(0..0); remove(2..2) } }
        }
    }

    @Test
    fun `tracked and untracked edits give the same text`() {
        val edits: MutableKord.() -> Unit = { insert(1, "X"); remove(2..2) }

        assertKordMatches(kordOf("abc").edit(edits), "aXc")
        assertKordMatches(kordOf("abc").track().edit(edits).second, "aXc")
        assertKordMatches(kordOf("abc").track().edit(edits).second.untrack(), "aXc")
    }

    /**
     * ```
     * index   0 1 2 3 4 5 6
     * source  a b c d e f
     *         |
     * step 1  X Y a b c d e f
     *               ^ ^
     * result  X Y a d e f
     * ```
     */
    @Test
    fun `tracked edits give a source map`() {
        val source = kordOf("abcdef").track()
        val (map, result) = source.edit {
            insert(0, "XY")
            remove(3..4)
        }

        assertKordMatches(map.sourceKord, "abcdef")
        assertKordMatches(map.resultKord, "XYadef")
        assertKordMatches(result, "XYadef")

        assertSoftly {
            map.remapIndex(0) shouldBe 2
            map.remapIndex(3) shouldBe 3
            map.remapRange(1..2).isEmpty() shouldBe true
            map.remapRange(0..5) shouldBe 2..5
        }
    }

    /** Gives every source char a unique value, so it can be looked up in the result to check the source map. */
    @Test
    fun `random edits match a StringBuilder model and their source map`() = runTest {
        checkAll(Arb.list(crlfChunk, 0..8), editOps(crlfChunk, 1..12)) { initial, ops ->
            // Private use area, which is not used by any of the generators
            val source = CharArray(initial.sumOf { it.length }) { '\uE000' + it }.concatToString()
            val model = StringBuilder(source)

            val (map, result) = kordOf(source).track().edit {
                for (op in ops) {
                    if (op.seedB % 3 == 0 || model.isEmpty()) {
                        val at = op.position(model.length)
                        model.insert(at, op.text)
                        insert(at, op.text)
                    } else {
                        val range = op.range(model.length)
                        val text = if (op.seedB % 3 == 1) "" else op.text
                        model.setRange(range.first, range.last + 1, text)
                        replace(range, text)
                    }

                    withClue("after $op") { assertKordMatches(this, model.toString()) }
                }
            }

            assertKordMatches(result, model.toString())

            source.forEachIndexed { index, char ->
                val expected = model.indexOf(char)
                if (expected != -1) withClue("source index $index") { map.remapIndex(index) shouldBe expected }
            }
        }
    }
}
