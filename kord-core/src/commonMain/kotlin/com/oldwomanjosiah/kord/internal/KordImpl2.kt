package com.oldwomanjosiah.kord

import com.oldwomanjosiah.kord.internal.KordNode

internal class KordImpl2(
    override val configuration: KordConfig,
    val root: KordNode?,
) : Kord2 {
    fun editUntrack(block: MutableKord.() -> Unit): MutableKord {
        TODO("Not yet implemented")
    }

    fun editTracked(block: MutableKord.() -> Unit): Pair<SourceMap, TrackedKord> {
        TODO("Not yet implemented")
    }

    override fun isEmpty(): Boolean = root == null

    override val lines: Int = root?.lines ?: 0
    override val codepoints: Int = root?.codepoints ?: 0
    override val length: Int = root?.length ?: 0

    override fun get(index: Int): Char {
        root?.get(index) ?: throw IndexOutOfBoundsException("Index $index out of bounds for length $length")
    }

    override fun subSequence(startIndex: Int, endIndex: Int): CharSequence {
        TODO("Not yet implemented")
    }

    override fun indexToPosition(index: Int): Position {
        TODO("Not yet implemented")
    }

    override fun positionToIndex(position: Position): Int {
        TODO("Not yet implemented")
    }
}
