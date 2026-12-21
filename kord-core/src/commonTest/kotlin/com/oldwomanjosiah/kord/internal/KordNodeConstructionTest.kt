package com.oldwomanjosiah.kord.internal

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import kotlin.test.Test

/** Invariants enforced and cached when a node is built. */
class KordNodeConstructionTest {
    @Test
    fun `empty chunks are rejected`() {
        shouldThrow<IllegalArgumentException> { leaf2("", 0) }
        shouldThrow<IllegalArgumentException> { node2("", 0, left = leaf2("a", -1), right = leaf2("b", -1)) }
    }

    @Test
    fun `indices of the node's own chunk account for the left subtree`() {
        val root = node2("cd", 0, left = leaf2("ab", -1), right = leaf2("e", -1))
        root.contentStart shouldBe 2
        root.contentEnd shouldBe 4
        root.length shouldBe 5
    }

    @Test
    fun `first and last char come from the outermost chunks`() {
        val root = node2("m", 0, left = node2("b", -1, left = leaf2("a", -2)), right = node2("y", -1, right = leaf2("z", -2)))
        root.first shouldBe 'a'
        root.last shouldBe 'z'
    }
}
