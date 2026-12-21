package com.oldwomanjosiah.kord.internal

import com.oldwomanjosiah.kord.kord2Of
import io.kotest.assertions.assertSoftly
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.withClue
import io.kotest.property.Arb
import io.kotest.property.arbitrary.list
import io.kotest.property.checkAll
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

class KordReplaceTest {
    @Test
    fun `replace at start middle and end`() {
        assertSoftly {
            assertKordMatches(kord2Of("abcd").replace(0..0, "XY"), "XYbcd")
            assertKordMatches(kord2Of("abcd").replace(1..2, "X"), "aXd")
            assertKordMatches(kord2Of("abcd").replace(3..3, "XY"), "abcXY")
        }
    }

    @Test
    fun `replace everything`() {
        assertKordMatches(kord2Of("ab", "cd").replace(0..3, "X"), "X")
    }

    @Test
    fun `replace across parts`() {
        assertKordMatches(kord2Of("ab", "cd", "ef").replace(1..4, "X"), "aXf")
    }

    @Test
    fun `replace with empty text removes`() {
        assertKordMatches(kord2Of("abcd").replace(1..2, ""), "ad")
    }

    @Test
    fun `replace of an empty range inserts`() {
        assertSoftly {
            assertKordMatches(kord2Of("abc").replace(1 until 1, "X"), "aXbc")
            assertKordMatches(kord2Of("abc").replace(3 until 3, "X"), "abcX")
            assertKordMatches(kord2Of().replace(0 until 0, "X"), "X")
        }
    }

    @Test
    fun `replace does not modify the original`() {
        val k = kord2Of("abc")
        k.replace(0..1, "X")
        assertKordMatches(k, "abc")
    }

    @Test
    fun `replace starting between CR and LF replaces exactly the requested range`() {
        assertKordMatches(kord2Of("a\r\nbc").replace(2..3, "X"), "a\rXc")
    }

    @Test
    fun `replace producing a CRLF across chunks counts it once`() {
        assertKordMatches(kord2Of("a\rxb").replace(2..2, "\n"), "a\r\nb")
    }

    @Test
    fun `replace out of range throws`() {
        assertSoftly {
            shouldThrow<IndexOutOfBoundsException> { kord2Of("abc").replace(-1..0, "x") }
            shouldThrow<IndexOutOfBoundsException> { kord2Of("abc").replace(0..3, "x") }
            shouldThrow<IndexOutOfBoundsException> { kord2Of("abc").replace(3..3, "x") }
            shouldThrow<IndexOutOfBoundsException> { kord2Of().replace(0..0, "x") }
        }
    }

    @Test
    fun `random replaces match a StringBuilder model`() = runTest {
        checkAll(Arb.list(plainChunk, 1..10), editOps(plainChunk, 1..20)) { initial, ops ->
            checkAgainstModel(initial, ops)
        }
    }

    @Test
    fun `random replaces in CRLF-heavy text match a StringBuilder model`() = runTest {
        checkAll(Arb.list(crlfChunk, 1..10), editOps(crlfChunk, 1..20)) { initial, ops ->
            checkAgainstModel(initial, ops)
        }
    }

    private fun checkAgainstModel(initial: List<String>, ops: List<Edit>) {
        val model = StringBuilder(initial.joinToString(""))
        var kord = kord2Of(initial)

        ops.forEachIndexed { i, op ->
            val range = op.range(model.length)
            model.setRange(range.first, range.last + 1, op.text)
            kord = kord.replace(range, op.text)

            withClue("after op #$i replace($range, ${op.text.debug()})") { assertKordMatches(kord, model.toString()) }
        }
    }
}
