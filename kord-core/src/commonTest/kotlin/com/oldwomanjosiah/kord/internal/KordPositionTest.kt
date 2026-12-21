package com.oldwomanjosiah.kord.internal

import com.oldwomanjosiah.kord.KordConfig
import com.oldwomanjosiah.kord.KordImpl2
import com.oldwomanjosiah.kord.Position
import com.oldwomanjosiah.kord.internal.KordNode2.Companion.mergeRight
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.list
import io.kotest.property.checkAll
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test

/** Conversions between char indices and line/column positions. */
class KordPositionTest {
    private val lspLineBreak = Regex("\r\n|\r|\n")

    private fun kord2(chunks: List<String>, rng: Random = Random(0)) = KordImpl2(
        KordConfig.Default,
        chunks.fold(null as KordNode2?) { acc, s -> acc.mergeRight(KordNode2(view(s), rng.nextInt())) },
    )

    /** The `[start, end]` index range of every line in the string, excluding its line ending. */
    private fun String.refLines(): List<IntRange> {
        val breaks = lspLineBreak.findAll(this).map { it.range }.toList()
        val starts = listOf(0) + breaks.map { it.last + 1 }
        val ends = breaks.map { it.first } + length

        return starts.zip(ends) { start, end -> start..end }
    }

    private fun assertPositionsMatch(kord: KordImpl2, text: String) {
        val lines = text.refLines()
        kord.lines shouldBe lines.size

        for ((line, range) in lines.withIndex()) {
            for (index in range) {
                val position = Position(line, index - range.first)

                withClue("$position <-> $index") {
                    kord.positionToIndex(position) shouldBe index
                    kord.indexToPosition(index) shouldBe position
                }
            }

            for (column in listOf(-1, range.last - range.first + 1, range.last - range.first + 2, Int.MAX_VALUE)) {
                withClue("line $line, column $column") {
                    shouldThrow<IndexOutOfBoundsException> { kord.positionToIndex(Position(line, column)) }
                }
            }
        }

        for (line in listOf(-1, lines.size)) {
            shouldThrow<IndexOutOfBoundsException> { kord.positionToIndex(Position(line, 0)) }
        }
    }

    @Test
    fun `empty kord only has the zero position`() {
        val kord = kord2(emptyList())

        kord.positionToIndex(Position.Zero) shouldBe 0
        shouldThrow<IndexOutOfBoundsException> { kord.positionToIndex(Position(0, 1)) }
        shouldThrow<IndexOutOfBoundsException> { kord.positionToIndex(Position(1, 0)) }
    }

    @Test
    fun `line spanning several chunks`() = runTest {
        checkAll(seed) { sd ->
            assertPositionsMatch(kord2(listOf("a\nb", "cd", "ef", "g\nh"), Random(sd)), "a\nbcdefg\nh")
        }
    }

    @Test
    fun `CRLF split across chunks in every tree shape`() = runTest {
        checkAll(seed) { sd ->
            assertPositionsMatch(kord2(listOf("a\r", "\n", "b\r", "\nc\r", "\r"), Random(sd)), "a\r\nb\r\nc\r\r")
        }
    }

    @Test
    fun `positions match reference`() = runTest {
        checkAll(Arb.list(crlfChunk, 1..12), seed) { chunks, sd ->
            withClue("chunks ${chunks.map { it.debug() }}") {
                assertPositionsMatch(kord2(chunks, Random(sd)), chunks.joinToString(""))
            }
        }
    }
}
