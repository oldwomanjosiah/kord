package com.oldwomanjosiah.kord.internal

import com.oldwomanjosiah.kord.kord2Of
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.list
import io.kotest.property.checkAll
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

/** [com.oldwomanjosiah.kord.Kord2.lines] through the public API, especially CRLF pairs formed or split by edits. */
class KordLineCountTest {
    @Test
    fun `line count is one more than the line breaks`() {
        assertSoftly {
            kord2Of().lines shouldBe 1
            kord2Of("abc").lines shouldBe 1
            kord2Of("a\nb").lines shouldBe 2
            kord2Of("a\n").lines shouldBe 2
            kord2Of("a\r\nb\rc\n").lines shouldBe 4
            // Not line breaks in the LSP spec
            kord2Of("a\u000Bb\u000Cc\u0085d\u2028e\u2029").lines shouldBe 1
        }
    }

    @Test
    fun `CRLF split across factory parts counts once`() {
        kord2Of("a\r", "\nb").lines shouldBe 2
        kord2Of("a\r", "\n", "b\r", "\nc").lines shouldBe 3
    }

    @Test
    fun `inserting LF after a trailing CR does not add a line`() {
        assertKordMatches(kord2Of("a\r").insert(2, "\n"), "a\r\n")
    }

    @Test
    fun `inserting CR before a leading LF does not add a line`() {
        assertKordMatches(kord2Of("\nb").insert(0, "\r"), "\r\nb")
    }

    @Test
    fun `line count tracks random inserts`() = runTest {
        checkAll(Arb.list(crlfChunk, 0..5), editOps(crlfChunk)) { initial, ops ->
            var kord = kord2Of(initial)
            for (op in ops) {
                kord = kord.insert(op.position(kord.length), op.text)
                kord.lines shouldBe kord.text().refLspNewlines() + 1
            }
        }
    }
}
