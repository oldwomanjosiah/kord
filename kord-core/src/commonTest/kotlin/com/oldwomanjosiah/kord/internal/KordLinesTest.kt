package com.oldwomanjosiah.kord.internal

import com.oldwomanjosiah.kord.Kord
import com.oldwomanjosiah.kord.kordOf
import io.kotest.assertions.assertSoftly
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.list
import io.kotest.property.checkAll
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test

/** [Kord.lineRange] and iterating over [Kord.lines]. */
class KordLinesTest {
    private fun Kord.lineTexts(range: IntRange = 0..<lines) = lines(range).map { it.contents }

    @Test
    fun `lines do not include their line ending`() {
        kordOf("a\nbc\r\nd\re").lineTexts() shouldBe listOf("a", "bc", "d", "e")
    }

    @Test
    fun `blank lines are empty`() {
        val kord = kordOf("\n\r\n\r")

        kord.lineTexts() shouldBe listOf("", "", "", "")
        // Compares the start, as all empty ranges are equal
        (0..3).map { kord.lineRange(it).first } shouldBe listOf(0, 1, 3, 4)
        (0..3).all { kord.lineRange(it).isEmpty() } shouldBe true
    }

    @Test
    fun `an empty kord has one empty line`() {
        kordOf().lineTexts() shouldBe listOf("")
    }

    @Test
    fun `only the requested lines are included`() {
        val kord = kordOf("a\nb\nc\nd")

        kord.lines(1..2).map { Triple(it.lineIdx, it.contents, it.contentsRange) } shouldBe
            listOf(Triple(1, "b", 2..2), Triple(2, "c", 4..4))
        kord.lines(2..<2).toList().shouldBeEmpty()
    }

    @Test
    fun `a line is a char sequence of its contents`() {
        // The middle line is split over several nodes
        val line = kordOfChunks(listOf("a\nb", "cd", "e\r", "\nf")).lines(1..1).single()

        assertSoftly {
            line.length shouldBe 4
            line.toList() shouldBe listOf('b', 'c', 'd', 'e')
            line.subSequence(1, 3).toString() shouldBe "cd"
            line.toString() shouldBe "bcde"
            line.contentEquals("bcde") shouldBe true
            shouldThrow<IndexOutOfBoundsException> { line[-1] }
            shouldThrow<IndexOutOfBoundsException> { line[4] }
        }
    }

    @Test
    fun `a blank line is an empty char sequence`() {
        kordOf("\n\r\n").lines(0..2).forEach {
            it.length shouldBe 0
            it.toString() shouldBe ""
        }
    }

    @Test
    fun `out of range throws`() {
        assertSoftly {
            shouldThrow<IndexOutOfBoundsException> { kordOf("a\nb").lineRange(-1) }
            shouldThrow<IndexOutOfBoundsException> { kordOf("a\nb").lineRange(2) }
            shouldThrow<IndexOutOfBoundsException> { kordOf("a\nb").lines(-1..0) }
            shouldThrow<IndexOutOfBoundsException> { kordOf("a\nb").lines(0..2) }
        }
    }

    @Test
    fun `lines match reference`() = runTest {
        checkAll(Arb.list(crlfChunk, 1..12), seed) { chunks, sd ->
            val text = chunks.joinToString("")
            val kord = kordOfChunks(chunks, Random(sd))

            withClue("chunks ${chunks.map { it.debug() }}") {
                kord.lines(0..<kord.lines).map { it.contentsRange.first to it.contents } shouldBe
                    text.refLines().map { it.first to text.substring(it.first, it.last) }
            }
        }
    }
}
