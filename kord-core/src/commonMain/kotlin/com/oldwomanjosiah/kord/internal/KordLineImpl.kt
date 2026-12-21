package com.oldwomanjosiah.kord.internal

import com.oldwomanjosiah.kord.KordLine

internal class KordLineImpl(
    kord: KordImpl,
    override val lineIdx: Int,
): KordLine {
    override val contentsRange: IntRange = kord.lineRange(lineIdx)
    override val contents: String by lazy { kord.subSequence(contentsRange).toString() }

    // Known without having to read the contents
    override val length: Int get() = contentsRange.last - contentsRange.first + 1

    override fun get(index: Int): Char = contents[index]
    override fun subSequence(startIndex: Int, endIndex: Int): CharSequence = contents.subSequence(startIndex, endIndex)
    override fun toString(): String = contents
}
