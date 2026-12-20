package com.oldwomanjosiah.kord

import com.oldwomanjosiah.kord.internal.KordNode2
import com.oldwomanjosiah.kord.internal.accumulateLe
import com.oldwomanjosiah.kord.internal.countNewlines
import com.oldwomanjosiah.kord.internal.isNewline
import com.oldwomanjosiah.kord.internal.KordNode2.Companion.newlines
import com.oldwomanjosiah.kord.internal.KordNode2.Companion.length
import com.oldwomanjosiah.kord.internal.KordNode2.Companion.codepoints

internal class KordImpl2(
    override val configuration: KordConfig,
    val root: KordNode2?,
) : Kord2 {
    fun editUntrack(block: MutableKord.() -> Unit): MutableKord {
        TODO("Not yet implemented")
    }

    fun editTracked(block: MutableKord.() -> Unit): Pair<SourceMap, TrackedKord> {
        TODO("Not yet implemented")
    }

    override fun isEmpty(): Boolean = root == null

    override val lines: Int = (root?.newlines ?: 0) + 1
    override val codepoints: Int = root?.codepoints ?: 0
    override val length: Int = root?.length ?: 0

    override fun get(index: Int): Char {
        return root?.get(index) ?: throw IndexOutOfBoundsException("Index $index out of bounds for length $length")
    }

    override fun subSequence(startIndex: Int, endIndex: Int): CharSequence {
        TODO("Not yet implemented")
    }

    override fun indexToPosition(index: Int): Position {
        if (index !in 0..length)
            throw IndexOutOfBoundsException("Index $index out of bounds for length $length")

        fun indexToPositionInner(
            node: KordNode2,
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

        return indexToPositionInner(root!!, index, 0, 0, null)
    }

    override fun positionToIndex(position: Position): Int {
        /**
         * Get the index of the given position in the given node, assuming that the position is within the node.
         *
         * This return a pair of the current index, and how many more characters are needed to reach the given position.
         * If the second is non-zero, then the position was _after_ the end of the node, and the caller should continue searching forwards
         * until that many chars are consumed.
         */
        fun positionToIndexInner(
            node: KordNode2,
            position: Position,
            lastLeftChar: Char?,
        ): Pair<Int, Int> {
            when {
                node.left != null && position.line <= node.left.newlines -> {
                    val (curr, needs) = positionToIndexInner(
                        node.left,
                        position,
                        lastLeftChar,
                    )

                    when (needs) {
                        0 -> curr to needs
                        
                    }
                }
            }
        }
    }
}
