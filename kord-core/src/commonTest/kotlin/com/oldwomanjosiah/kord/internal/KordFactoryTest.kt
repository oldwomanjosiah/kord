package com.oldwomanjosiah.kord.internal

import com.oldwomanjosiah.kord.kord2Of
import io.kotest.assertions.assertSoftly
import io.kotest.property.Arb
import io.kotest.property.arbitrary.list
import io.kotest.property.checkAll
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

class KordFactoryTest {
    @Test
    fun `empty factory gives an empty kord`() {
        assertKordMatches(kord2Of(), "")
    }

    @Test
    fun `factory concatenates its arguments`() {
        assertSoftly {
            assertKordMatches(kord2Of("ab"), "ab")
            assertKordMatches(kord2Of("ab", "cd", "e"), "abcde")
            assertKordMatches(kord2Of("a\r", "\nb"), "a\r\nb")
        }
    }

    @Test
    fun `empty arguments are ignored`() {
        assertSoftly {
            assertKordMatches(kord2Of(""), "")
            assertKordMatches(kord2Of("", ""), "")
            assertKordMatches(kord2Of("", "ab", ""), "ab")
        }
    }

    @Test
    fun `text longer than a chunk is split up`() {
        val text = "0123456789".repeat(500)

        assertKordMatches(kord2Of(text), text)
        assertKordMatches(kord2Of("a", text, "b"), "a${text}b")
    }

    @Test
    fun `factory matches the concatenation of any parts`() = runTest {
        checkAll(Arb.list(chunkOf(crlfChars, 0..8), 0..20)) { parts ->
            assertKordMatches(kord2Of(parts), parts.joinToString(""))
        }
    }
}
