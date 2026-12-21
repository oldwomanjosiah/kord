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

class KordRemoveTest {
    @Test
    fun `remove from start middle and end`() {
        assertSoftly {
            assertKordMatches(kord2Of("abcd").remove(0..0), "bcd")
            assertKordMatches(kord2Of("abcd").remove(1..2), "ad")
            assertKordMatches(kord2Of("abcd").remove(3..3), "abc")
        }
    }

    @Test
    fun `remove everything gives an empty kord`() {
        assertKordMatches(kord2Of("ab", "cd").remove(0..3), "")
    }

    @Test
    fun `remove across parts`() {
        assertKordMatches(kord2Of("ab", "cd", "ef").remove(1..4), "af")
    }

    @Test
    fun `remove of an empty range is a no-op`() {
        assertSoftly {
            assertKordMatches(kord2Of("abc").remove(1 until 1), "abc")
            assertKordMatches(kord2Of("abc").remove(0 until 0), "abc")
            assertKordMatches(kord2Of().remove(0 until 0), "")
        }
    }

    @Test
    fun `remove does not modify the original`() {
        val k = kord2Of("abc")
        k.remove(0..1)
        assertKordMatches(k, "abc")
    }

    @Test
    fun `remove a whole CRLF pair`() {
        assertKordMatches(kord2Of("a\r\nb").remove(1..2), "ab")
        assertKordMatches(kord2Of("a\r", "\nb").remove(1..2), "ab")
    }

    @Test
    fun `remove starting between CR and LF removes exactly the requested range`() {
        assertKordMatches(kord2Of("a\r\nbc").remove(2..3), "a\rc")
    }

    @Test
    fun `remove joining a CR and an LF counts them as one line break`() {
        assertKordMatches(kord2Of("a\rx\nb").remove(2..2), "a\r\nb")
    }

    @Test
    fun `remove out of range throws`() {
        assertSoftly {
            shouldThrow<IndexOutOfBoundsException> { kord2Of("abc").remove(-1..0) }
            shouldThrow<IndexOutOfBoundsException> { kord2Of("abc").remove(0..3) }
            shouldThrow<IndexOutOfBoundsException> { kord2Of("abc").remove(3..3) }
            shouldThrow<IndexOutOfBoundsException> { kord2Of().remove(0..0) }
        }
    }

    @Test
    fun `random removes match a StringBuilder model`() = runTest {
        checkAll(Arb.list(plainChunk, 1..10), editOps(plainChunk, 1..10)) { initial, ops ->
            checkAgainstModel(initial, ops)
        }
    }

    @Test
    fun `random removes from CRLF-heavy text match a StringBuilder model`() = runTest {
        checkAll(Arb.list(crlfChunk, 1..10), editOps(crlfChunk, 1..10)) { initial, ops ->
            checkAgainstModel(initial, ops)
        }
    }

    private fun checkAgainstModel(initial: List<String>, ops: List<Edit>) {
        val model = StringBuilder(initial.joinToString(""))
        var kord = kord2Of(initial)

        ops.forEachIndexed { i, op ->
            if (model.isEmpty()) return
            val range = op.range(model.length)
            model.deleteRange(range.first, range.last + 1)
            kord = kord.remove(range)

            withClue("after op #$i remove($range)") { assertKordMatches(kord, model.toString()) }
        }
    }
}
