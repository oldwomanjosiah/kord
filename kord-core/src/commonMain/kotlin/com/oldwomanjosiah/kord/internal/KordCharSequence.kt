package com.oldwomanjosiah.kord.internal

/** The chars from [startIndex] until [endIndexExclusive] of [delegate], indexed from the start of that range. */
internal class KordCharSequence(
    val delegate: KordNode?,
    val startIndex: Int,
    val endIndexExclusive: Int,
): CharSequence {
    override val length: Int get() = endIndexExclusive - startIndex

    override fun get(index: Int): Char {
        if (index !in 0..<length)
            throw IndexOutOfBoundsException("Index $index out of bounds for length $length")

        return delegate!![startIndex + index]
    }

    override fun subSequence(startIndex: Int, endIndex: Int): CharSequence {
        if (startIndex < 0 || endIndex > length || startIndex > endIndex)
            throw IndexOutOfBoundsException("Cannot get subSequence [$startIndex, $endIndex) of length $length")

        return KordCharSequence(
            delegate,
            this.startIndex + startIndex,
            this.startIndex + endIndex,
        )
    }

    override fun toString(): String = buildString(length) {
        delegate?.chunks(startIndex..<endIndexExclusive)?.forEach { append(it.contents.toString()) }
    }
}
