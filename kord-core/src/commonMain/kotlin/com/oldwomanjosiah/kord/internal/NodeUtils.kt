package com.oldwomanjosiah.kord.internal

import com.oldwomanjosiah.kord.KordConfig
import com.oldwomanjosiah.kord.internal.NodeBuffer.View

internal fun KordConfig.countNewlines(
    appendingToChar: Char?,
    content: CharSequence,
    startIndex: Int = 0,
    endIndexExclusive: Int = content.length,
): Int {
    if (startIndex == endIndexExclusive) return 0

    return when (lineEndings) {
        KordConfig.Lines.LSP -> {
            var curr = 0
            var idx = startIndex + if (appendingToChar == '\r' && content[startIndex] == '\n') 1 else 0

            while (idx < endIndexExclusive) {
                curr += when (content[idx++]) {
                    '\r' -> {
                        if (content.getOrNull(idx) == '\n') idx += 1

                        1
                    }

                    '\n' -> 1

                    else -> 0
                }
            }
            curr
        }
    }
}

internal fun KordConfig.isNewline(char: Char) = when (lineEndings) {
    KordConfig.Lines.LSP -> char == '\n' ||  char == '\r'
}

internal fun KordConfig.newlinePairCorrection(left: Char?, right: Char?) = when (lineEndings) {
    KordConfig.Lines.LSP -> if (left == '\r' && right == '\n') -1 else 0
}

internal fun KordConfig.codepintPairCorrection(left: Char?, right: Char?) =
    if (left?.isHighSurrogate() == true && right?.isLowSurrogate() == true) -1 else 0

internal fun KordConfig.accumulateLe(
    left: Pair<Int, Char?>,
    right: Pair<Int, Char?>,
): Int = when (lineEndings) {
    KordConfig.Lines.LSP -> {
        val (leftCount, leftLast) = left
        val (rightCount, rightFirst) = right

        leftCount + rightCount + newlinePairCorrection(leftLast, rightFirst)
    }
}

internal fun KordConfig.accumulateLe(
    left: Pair<Int, Char?>,
    middle: Pair<Int, Pair<Char, Char>>,
    right: Pair<Int, Char?>,
): Int = when (lineEndings) {
    KordConfig.Lines.LSP -> {
        val (leftCount, leftLast) = left
        val (middleCount, middleChars) = middle
        val (middleFirst, middleLast) = middleChars
        val (rightCount, rightFirst) = right

        leftCount +
            middleCount +
            rightCount +
            newlinePairCorrection(leftLast, middleFirst) +
            newlinePairCorrection(middleLast, rightFirst)
    }
}

internal fun KordConfig.findStartOfLine(
    inChars: CharSequence,
    line: Int
): Int {
    var currentLineOffset = 0
    var currentOffset = 0

    if (line == 0) return 0
    if (inChars.isEmpty()) return -1

    do {
        if (isNewline(inChars[currentOffset++])) {
            currentLineOffset += 1

            while (
                currentOffset < inChars.length && newlinePairCorrection(
                    inChars.getOrNull(currentOffset - 1),
                    inChars.getOrNull(currentOffset),
                ) == -1
            ) ++currentOffset

            if (currentLineOffset == line) return currentOffset
        }

    } while (currentOffset < inChars.length)

    return -1
}

internal fun KordConfig.accumulateCodepoint(
    left: Pair<Int, Char?>,
    right: Pair<Int, Char?>,
): Int = when (lineEndings) {
    KordConfig.Lines.LSP -> {
        val (leftCount, leftLast) = left
        val (rightCount, rightFirst) = right

        leftCount + rightCount + codepintPairCorrection(leftLast, rightFirst)
    }
}

internal fun KordConfig.accumulateCodepoint(
    left: Pair<Int, Char?>,
    middle: Pair<Int, Pair<Char, Char>>,
    right: Pair<Int, Char?>,
): Int = when (lineEndings) {
    KordConfig.Lines.LSP -> {
        val (leftCount, leftLast) = left
        val (middleCount, middleChars) = middle
        val (middleFirst, middleLast) = middleChars
        val (rightCount, rightFirst) = right

        leftCount +
            middleCount +
            rightCount +
            codepintPairCorrection(leftLast, middleFirst) +
            codepintPairCorrection(middleLast, rightFirst)
    }
}

@Suppress("UnusedReceiverParameter") // we may want to configure this in the future
internal fun KordConfig.countCodepoints(
    appendingToChar: Char?,
    content: CharSequence,
    startIndex: Int = 0,
    endIndexExclusive: Int = content.length,
): Int {
    var curr = 0
    var idx = startIndex

    if (startIndex == endIndexExclusive) return 0

    // Skip over the low surrogate if we are appending it to a high surrogate,
    // since that pair will have already been counted by the previous content.
    if (codepintPairCorrection(appendingToChar, content[startIndex]) == -1) idx += 1

    while (idx < endIndexExclusive) {
        // If we are currently pointing at a high surrogate,
        // and the next char is a low skip over it.
        if (
            content[idx++].isHighSurrogate()
            && content.getOrNull(idx)?.isLowSurrogate() == true
        ) idx += 1

        curr += 1
    }

    return curr
}

/** Multiplier for text hashes, the same one as used by [String.hashCode] on the JVM. */
internal const val HASH_PRIME = 31

/** [HASH_PRIME] to the power of [length], by repeated squaring. Overflow is expected. */
internal fun hashFactorForLength(length: Int): Int {
    var result = 1
    var base = HASH_PRIME
    var remaining = length

    while (remaining > 0) {
        if (remaining and 1 == 1) result *= base

        base *= base
        remaining = remaining shr 1
    }

    return result
}

internal val Int.nextPowerOf2: Int
    inline get() {
        val nearest = takeHighestOneBit()

        return when {
            nearest < this -> nearest.shl(1)
            else -> nearest
        }
    }

/**
 * True when char [index] of this view and char [otherIndex] of [other] are the same slot
 * of the same buffer. The chars from there on are then identical for as long as both
 * views last, with no need to compare them.
 */
internal fun NodeBuffer.View.sharesStorageAt(index: Int, other: View, otherIndex: Int): Boolean =
    buffer === other.buffer && startIndex + index == other.startIndex + otherIndex

/** Compares [count] chars from [index] in this view with [count] chars from [otherIndex] in [other]. */
internal fun NodeBuffer.View.regionMatches(index: Int, other: View, otherIndex: Int, count: Int): Boolean {
    val a = buffer.buffer
    val b = other.buffer.buffer
    val aStart = startIndex + index
    val bStart = other.startIndex + otherIndex

    for (k in 0 until count) {
        if (a[aStart + k] != b[bStart + k]) return false
    }

    return true
}
