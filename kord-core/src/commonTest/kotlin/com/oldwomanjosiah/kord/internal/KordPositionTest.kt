package com.oldwomanjosiah.kord.internal

import com.oldwomanjosiah.kord.Kord
import com.oldwomanjosiah.kord.Position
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
    private fun assertPositionsMatch(kord: Kord, text: String) {
        val lines = text.refLines()
        kord.lines shouldBe lines.size

        for ((line, range) in lines.withIndex()) {
            for (index in range) {
                val position = Position(line, index - range.first)

                withClue("$position <-> $index") {
                    kord.positionToIndex(position) shouldBe index
                    kord.positionToIndexClamped(position) shouldBe index
                    kord.indexToPosition(index) shouldBe position
                }
            }

            for (column in listOf(-1, range.last - range.first + 1, range.last - range.first + 2, Int.MAX_VALUE)) {
                withClue("line $line, column $column") {
                    shouldThrow<IndexOutOfBoundsException> { kord.positionToIndex(Position(line, column)) }
                    kord.positionToIndexClamped(Position(line, column)) shouldBe if (column < 0) range.first else range.last
                }
            }
        }

        for (line in listOf(-1, lines.size)) {
            shouldThrow<IndexOutOfBoundsException> { kord.positionToIndex(Position(line, 0)) }
        }

        kord.positionToIndexClamped(Position(-1, 1)) shouldBe 0
        kord.positionToIndexClamped(Position(lines.size, 0)) shouldBe text.length
        kord.positionToIndexClamped(Position(Int.MAX_VALUE, Int.MAX_VALUE)) shouldBe text.length
    }

    @Test
    fun `empty kord only has the zero position`() {
        val kord = kordOfChunks(emptyList())

        kord.positionToIndex(Position.Zero) shouldBe 0
        kord.indexToPosition(0) shouldBe Position.Zero
        kord.positionToIndexClamped(Position(3, 4)) shouldBe 0
        shouldThrow<IndexOutOfBoundsException> { kord.positionToIndex(Position(0, 1)) }
        shouldThrow<IndexOutOfBoundsException> { kord.positionToIndex(Position(1, 0)) }
    }

    @Test
    fun `line spanning several chunks`() = runTest {
        checkAll(seed) { sd ->
            assertPositionsMatch(kordOfChunks(listOf("a\nb", "cd", "ef", "g\nh"), Random(sd)), "a\nbcdefg\nh")
        }
    }

    @Test
    fun `CRLF split across chunks in every tree shape`() = runTest {
        checkAll(seed) { sd ->
            assertPositionsMatch(kordOfChunks(listOf("a\r", "\n", "b\r", "\nc\r", "\r"), Random(sd)), "a\r\nb\r\nc\r\r")
        }
    }

    @Test
    fun `positions match reference`() = runTest {
        checkAll(Arb.list(crlfChunk, 1..12), seed) { chunks, sd ->
            withClue("chunks ${chunks.map { it.debug() }}") {
                assertPositionsMatch(kordOfChunks(chunks, Random(sd)), chunks.joinToString(""))
            }
        }
    }
}
