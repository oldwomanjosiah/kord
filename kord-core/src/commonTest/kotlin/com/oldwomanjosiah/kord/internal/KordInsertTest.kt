package com.oldwomanjosiah.kord.internal

import com.oldwomanjosiah.kord.kord2Of
import io.kotest.assertions.assertSoftly
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.list
import io.kotest.property.checkAll
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

class KordInsertTest {
    @Test
    fun `insert at start middle and end`() {
        assertSoftly {
            assertKordMatches(kord2Of("ab").insert(0, "X"), "Xab")
            assertKordMatches(kord2Of("ab").insert(1, "X"), "aXb")
            assertKordMatches(kord2Of("ab").insert(2, "X"), "abX")
        }
    }

    @Test
    fun `insert without a position appends`() {
        assertKordMatches(kord2Of("ab").insert("cd"), "abcd")
        assertKordMatches(kord2Of().insert("cd"), "cd")
    }

    @Test
    fun `insert into an empty kord`() {
        assertKordMatches(kord2Of().insert(0, "abc"), "abc")
    }

    @Test
    fun `insert next to whitespace`() {
        assertSoftly {
            assertKordMatches(kord2Of("a b").insert(1, "X"), "aX b")
            assertKordMatches(kord2Of("a b").insert(2, "X"), "a Xb")
        }
    }

    @Test
    fun `insert between CR and LF lands between them`() {
        assertKordMatches(kord2Of("a\r\nb").insert(2, "X"), "a\rX\nb")
        assertKordMatches(kord2Of("a\r", "\nb").insert(2, "X"), "a\rX\nb")
    }

    @Test
    fun `insert of empty text is a no-op`() {
        assertKordMatches(kord2Of("abc").insert(1, ""), "abc")
        assertKordMatches(kord2Of().insert(0, ""), "")
    }

    @Test
    fun `insert does not modify the original`() {
        val k = kord2Of("abc")
        k.insert(1, "X")
        assertKordMatches(k, "abc")
    }

    @Test
    fun `insert out of range throws`() {
        assertSoftly {
            shouldThrow<IndexOutOfBoundsException> { kord2Of("abc").insert(-1, "x") }
            shouldThrow<IndexOutOfBoundsException> { kord2Of("abc").insert(4, "x") }
            shouldThrow<IndexOutOfBoundsException> { kord2Of().insert(1, "x") }
        }
    }

    @Test
    fun `random plain inserts match a StringBuilder model`() = runTest {
        checkAll(Arb.list(plainChunk, 0..5), editOps(plainChunk)) { initial, ops -> checkAgainstModel(initial, ops) }
    }

    @Test
    fun `random CRLF-heavy inserts match a StringBuilder model`() = runTest {
        checkAll(Arb.list(crlfChunk, 0..5), editOps(crlfChunk)) { initial, ops -> checkAgainstModel(initial, ops) }
    }

    @Test
    fun `random surrogate-heavy inserts match a StringBuilder model`() = runTest {
        checkAll(Arb.list(surrogateChunk, 0..5), editOps(surrogateChunk)) { initial, ops -> checkAgainstModel(initial, ops) }
    }

    @Test
    fun `surrogate pair formed by an append is one codepoint`() {
        val kord = kord2Of("a\uD83D").insert("\uDE00b")

        assertKordMatches(kord, "a\uD83D\uDE00b")
        kord.codepoints shouldBe 3
    }

    private fun checkAgainstModel(initial: List<String>, ops: List<Edit>) {
        val model = StringBuilder(initial.joinToString(""))
        var kord = kord2Of(initial)

        ops.forEachIndexed { i, op ->
            val at = op.position(model.length)
            model.insert(at, op.text)
            kord = kord.insert(at, op.text)

            withClue("after op #$i insert($at, ${op.text.debug()})") { assertKordMatches(kord, model.toString()) }
        }
    }
}
