package com.oldwomanjosiah.kord.internal

import com.oldwomanjosiah.kord.Kord
import com.oldwomanjosiah.kord.KordChunk
import com.oldwomanjosiah.kord.KordConfig
import com.oldwomanjosiah.kord.KordLine
import com.oldwomanjosiah.kord.MutableKord
import com.oldwomanjosiah.kord.PersistentKord
import com.oldwomanjosiah.kord.Position
import com.oldwomanjosiah.kord.SourceMap
import com.oldwomanjosiah.kord.TrackedKord
import com.oldwomanjosiah.kord.internal.KordNode.Companion.length

internal class KordImpl(
    override val configuration: KordConfig,
    val root: KordNode?,
    val randomProvider: () -> Int,
) : Kord, CharSequence by KordCharSequence(root, 0, root.length) {
    fun editUntrack(block: MutableKord.() -> Unit): PersistentKord = MutableKordImpl(false, this)
        .apply(block)
        .currentRoot
        .let(::PersistentKordImpl)

    fun editTracked(block: MutableKord.() -> Unit): Pair<SourceMap, TrackedKord> = MutableKordImpl(true, this)
        .apply(block)
        .run {
            val new = TrackedKordImpl(currentRoot)

            SourceMapImpl(this@KordImpl, new, edits) to new
        }

    override fun isEmpty(): Boolean = root == null

    override val lines: Int = (root?.newlines ?: 0) + 1
    override val codepoints: Int = root?.codepoints ?: 0
    override val length: Int = root?.length ?: 0

    override fun chunks(charRange: IntRange): Iterable<KordChunk> {
        if (
            charRange.first !in 0..length
                || (!charRange.isEmpty() && charRange.last >= length)
        ) throw IndexOutOfBoundsException("Range $charRange out of bounds for length $length")

        return when {
            charRange.isEmpty() -> emptyList()
            else -> root!!.chunks(charRange)
        }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true

        val otherRoot = when (other) {
            is KordImpl -> other.root
            is PersistentKordImpl -> other.delegate.root
            is TrackedKordImpl -> other.delegate.root
            // This includes MutableKordImpl, whose contents can change
            else -> return false
        }

        return root.contentEquals(otherRoot)
    }

    override fun hashCode(): Int = root?.textHash ?: 0

    // Not included in the delegation to KordCharSequence, as toString is not a member of CharSequence
    override fun toString(): String = subSequence(0, length).toString()

    override fun indexToPosition(index: Int): Position {
        if (index !in 0..length)
            throw IndexOutOfBoundsException("Index $index out of bounds for length $length")

        fun indexToPositionInner(
            node: KordNode,
            index: Int,
            accLines: Int,
            accChars: Int,
            lastLeftChar: Char?,
        ): Position {
            return when {
                // Left of here we can pretend this node doesn't exist
                index < node.contentStart -> indexToPositionInner(node.left!!, index, accLines, accChars, lastLeftChar)

                // At or after the end, we accumulate left + this node and move down
                index >= node.contentEnd -> {
                    val accLines = when {
                        node.left == null -> configuration.accumulateLe(
                            left = accLines to lastLeftChar,
                            right = node.contentNewlines to node.buff.first(),
                        )

                        else -> configuration.accumulateLe(
                            left = accLines to lastLeftChar,
                            middle = node.left.newlines to (node.left.edgeChars),
                            right = node.contentNewlines to node.buff.first(),
                        )
                    }

                    val accChars = node.halfCharsSinceLastNewline ?: (node.contentEnd + accChars)

                    when {
                        node.right == null -> Position(accLines, accChars)

                        else -> indexToPositionInner(
                            node.right,
                            index - node.contentEnd,
                            accLines = accLines,
                            accChars = accChars,
                            lastLeftChar = node.buff.last()
                        )
                    }
                }

                // We are in the correct node, so we have to accumulate left + part of this node
                else -> {
                    val partialBuff = when {
                        index != node.contentStart -> node.buff.subSequence(0..<(index - node.contentStart))
                        else -> ""
                    }

                    val partialNewlines = configuration.countNewlines(null, partialBuff)

                    val newlines = when {
                        node.left == null -> configuration.accumulateLe(
                            left = accLines to lastLeftChar,
                            right = partialNewlines to partialBuff.firstOrNull(),
                        )

                        else -> configuration.accumulateLe(
                            left = accLines to lastLeftChar,
                            middle = node.left.newlines to (node.left.edgeChars),
                            right = partialNewlines to partialBuff.firstOrNull(),
                        )
                    }

                    val positionInLine = when (val idx = partialBuff.indexOfLast { configuration.isNewline(it) }) {
                        -1 -> {
                            val colBeforeBuff = when (val l = node.left) {
                                null -> accChars
                                else -> l.charsSinceLastNewline ?: (accChars + l.length)

                            }

                            colBeforeBuff + partialBuff.length
                        }

                        else -> partialBuff.length - idx - 1
                    }

                    Position(newlines, positionInLine)
                }
            }
        }

        // The only valid index in an empty kord is 0
        if (root == null) return Position.Zero

        return indexToPositionInner(root, index, 0, 0, null)
    }

    override fun positionToIndex(position: Position): Int {
        if (position.line in 0..<lines) {
            val start = startOfLine(position.line)
            val end = endOfLine(position.line)

            // Compared this way around so that a huge column can't overflow
            if (position.column in 0..(end - start)) return start + position.column
        }

        throw IndexOutOfBoundsException("$position out of bounds for Kord with $lines lines")
    }

    override fun positionToIndexClamped(position: Position): Int {
        if (position.line < 0) return 0
        if (position.line >= lines) return length

        val start = startOfLine(position.line)
        val end = endOfLine(position.line)

        return start + position.column.coerceIn(0, end - start)
    }

    override fun lineRange(line: Int): IntRange {
        if (line !in 0..<lines)
            throw IndexOutOfBoundsException("Line $line out of bounds for Kord with $lines lines")

        return startOfLine(line)..<endOfLine(line)
    }

    override fun lines(lineRange: IntRange): Iterable<KordLine> {
        if (!lineRange.isEmpty() && (lineRange.first < 0 || lineRange.last >= lines))
            throw IndexOutOfBoundsException("Lines $lineRange out of bounds for Kord with $lines lines")

        return Iterable { lineRange.asSequence().map { KordLineImpl(this, it) }.iterator() }
    }

    /** Get the index directly after the last char of [line], before its line ending. [line] must be in bounds. */
    private fun endOfLine(line: Int): Int {
        // Only the last line has no line ending
        if (line == lines - 1) return length

        val nextStart = startOfLine(line + 1)
        val isPair = nextStart >= 2
            && configuration.newlinePairCorrection(this[nextStart - 2], this[nextStart - 1]) == -1

        return nextStart - if (isPair) 2 else 1
    }

    /** Get the index of the first char of [line], which must be in bounds. */
    private fun startOfLine(line: Int): Int {
        /**
         * Get the absolute index of the first char of [line], which must start somewhere inside [node]
         * (or directly after it).
         *
         * [accLines] and [accChars] are the newlines and chars that come before [node], so [line] is always
         * absolute, and always greater than [accLines].
         *
         * [lastLeftChar] and [firstRightChar] are the chars directly on either side of [node], which are needed to
         * recognise a line ending that is split across nodes.
         */
        fun startOfLineInner(
            node: KordNode,
            line: Int,
            accLines: Int,
            accChars: Int,
            lastLeftChar: Char?,
            firstRightChar: Char?,
        ): Int {
            val linesBeforeContent = when {
                node.left == null -> accLines

                else -> configuration.accumulateLe(
                    left = accLines to lastLeftChar,
                    right = node.left.newlines to node.left.first,
                )
            }

            val lastCharBeforeContent = node.left?.last ?: lastLeftChar

            val linesAfterContent = configuration.accumulateLe(
                left = linesBeforeContent to lastCharBeforeContent,
                right = node.contentNewlines to node.buff.first(),
            )

            return when {
                // The newline we want is in the left, so we can pretend this node doesn't exist
                line <= linesBeforeContent -> startOfLineInner(
                    node.left!!,
                    line,
                    accLines = accLines,
                    accChars = accChars,
                    lastLeftChar = lastLeftChar,
                    firstRightChar = node.buff.first(),
                )

                // The newline we want is in the right, we accumulate left + this node and move down
                line > linesAfterContent -> startOfLineInner(
                    node.right!!,
                    line,
                    accLines = linesAfterContent,
                    accChars = accChars + node.contentEnd,
                    lastLeftChar = node.buff.last(),
                    firstRightChar = firstRightChar,
                )

                // We are in the correct node, so we have to find the newline in the buffer
                else -> {
                    // When the buffer starts with the second half of a line ending, that line has already been counted,
                    // but findStartOfLine will count it again. Look one line further to make up for it.
                    val alreadyCounted =
                        -configuration.newlinePairCorrection(lastCharBeforeContent, node.buff.first())

                    val startInBuff = configuration.findStartOfLine(
                        node.buff,
                        line - linesBeforeContent + alreadyCounted,
                    )

                    check(startInBuff != -1) { "Line $line was not in the node that should contain it" }

                    // When the newline is the last char in the buffer, its second half may be the next char after it
                    val splitNewline = when (startInBuff) {
                        node.buff.length -> -configuration.newlinePairCorrection(
                            node.buff.last(),
                            node.right?.first ?: firstRightChar,
                        )

                        else -> 0
                    }

                    accChars + node.contentStart + startInBuff + splitNewline
                }
            }
        }

        return when (line) {
            0 -> 0
            else -> startOfLineInner(root!!, line, 0, 0, null, null)
        }
    }
}
