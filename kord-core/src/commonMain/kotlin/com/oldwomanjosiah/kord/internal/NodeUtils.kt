package com.oldwomanjosiah.kord.internal

import com.oldwomanjosiah.kord.KordConfig
import com.oldwomanjosiah.kord.internal.NodeBuffer.View

internal val Char.isNewline: Boolean inline get() = when (this) {
    '\n', '\r', '\u000B', '\u000C', '\u0085', '\u2028', '\u2029' -> true
    else -> false
}

internal val CharSequence.newlines: Int get() = newlines()

internal fun CharSequence.newlines(start: Int = 0, end: Int = length): Int {
    if (start !in 0..length || end > length)
        throw IndexOutOfBoundsException("Cannot count newlines in span [$start, $end) of CharSequence with length $length")

    var idx = start
    var count = 0

    while (idx < end) {
        val curr = get(idx)
        val next = getOrNull(idx + 1)

        idx += when {
            curr == '\r' && next == '\n' -> {
                count += 1

                2
            }

            curr.isNewline -> {
                count += 1

                1
            }

            else -> 1
        }
    }

    return count
}

fun KordConfig.countNewlines(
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

fun KordConfig.isNewline(char: Char) = when (lineEndings) {
    KordConfig.Lines.LSP -> char == '\n' ||  char == '\r'
}

fun KordConfig.newlinePairCorrection(left: Char?, right: Char?) = when (lineEndings) {
    KordConfig.Lines.LSP -> if (left == '\r' && right == '\n') -1 else 0
}

fun KordConfig.codepintPairCorrection(left: Char?, right: Char?) =
    if (left?.isHighSurrogate() == true && right?.isLowSurrogate() == true) -1 else 0

fun KordConfig.accumulateLe(
    left: Pair<Int, Char?>,
    right: Pair<Int, Char?>,
): Int = when (lineEndings) {
    KordConfig.Lines.LSP -> {
        val (leftCount, leftLast) = left
        val (rightCount, rightFirst) = right

        leftCount + rightCount + newlinePairCorrection(leftLast, rightFirst)
    }
}

fun KordConfig.accumulateLe(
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

fun KordConfig.findStartOfLine(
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

fun KordConfig.accumulateCodepoint(
    left: Pair<Int, Char?>,
    right: Pair<Int, Char?>,
): Int = when (lineEndings) {
    KordConfig.Lines.LSP -> {
        val (leftCount, leftLast) = left
        val (rightCount, rightFirst) = right

        leftCount + rightCount + codepintPairCorrection(leftLast, rightFirst)
    }
}

fun KordConfig.accumulateCodepoint(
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
fun KordConfig.countCodepoints(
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

internal val KordNode?.length: Int inline get() = this?.length ?: 0
internal val KordNode?.newlines: Int inline get() = this?.newlines ?: 0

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
