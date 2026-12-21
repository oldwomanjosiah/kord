package com.oldwomanjosiah.kord.internal

import com.oldwomanjosiah.kord.internal.KordNode2.Companion.mergeRight
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeSameInstanceAs
import io.kotest.property.Arb
import io.kotest.property.arbitrary.list
import io.kotest.property.checkAll
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test

class KordNodeMergeTest {
    @Test
    fun `merge concatenates text and keeps the heap ordered`() = runTest {
        checkAll(Arb.list(plainChunk, 0..10), Arb.list(plainChunk, 0..10), seed) { a, b, sd ->
            val rng = Random(sd)
            val merged = build2(a, rng).mergeRight(build2(b, rng))

            merged.text() shouldBe (a + b).joinToString("")
            merged.chunkTexts() shouldBe a + b
            merged.isHeapOrdered().shouldBeTrue()
            merged.assertAggregates()
        }
    }

    @Test
    fun `merge with null is identity`() {
        val t = leaf2("ab", 0)
        t.mergeRight(null) shouldBeSameInstanceAs t
        null.mergeRight(t) shouldBeSameInstanceAs t
        null.mergeRight(null) shouldBe null
    }
}
