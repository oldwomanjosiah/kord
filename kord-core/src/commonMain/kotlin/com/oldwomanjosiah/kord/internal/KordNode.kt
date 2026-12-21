package com.oldwomanjosiah.kord.internal

import com.oldwomanjosiah.kord.KordChunk
import com.oldwomanjosiah.kord.KordConfig

internal class KordNode(
    val buff: NodeBuffer.View,

    val prio: Int,
    val left: KordNode? = null,
    val right: KordNode? = null,

    val contentNewlines: Int = buff.buffer.configuration.countNewlines(null, buff),
    val contentCodepoints: Int = buff.buffer.configuration.countCodepoints(null, buff),

    /** Hash of only [buff]. This is passed along to copies using the same [buff], even when it is not yet calculated. */
    private val contentHash: Lazy<Int> = lazy { buff.hashCode() },
) {
    companion object {
        fun createBulk(
            config: KordConfig,
            fromTextSegments: Iterable<String>,
            randomProvider: () -> Int,
        ): KordNode? {
            val maxSegmentLength = config.maxChunkSize * 3 / 4

            val viewIter = Iterable {
                iterator {
                    val newBuff = { requestedLen: Int? -> NodeBuffer(config, requestedLen ?: maxSegmentLength).view() }
                    var buffer: NodeBuffer.View? = null

                    val segmentIter = fromTextSegments.iterator()
                    for (segment in segmentIter) {
                        var start = 0

                        while (start < segment.length) {
                            val thisBuf = buffer ?: newBuff(if (segmentIter.hasNext()) null else minOf(segment.length - start, maxSegmentLength)).also { buffer = it }

                            val end = minOf(segment.length, start + (maxSegmentLength - thisBuf.length))

                            buffer = thisBuf.tryGrow(segment, start, end)!!
                            start = end

                            if (buffer!!.length >= maxSegmentLength) {
                                yield(buffer!!)
                                buffer = null
                            }
                        }
                    }

                    buffer?.takeIf { it.isNotEmpty() }?.let { yield(it)}
                }
            }

            return createBulk(viewIter, randomProvider)
        }

        internal fun createBulk(
            fromViews: Iterable<NodeBuffer.View>,
            randomProvider: () -> Int,
        ): KordNode? {
            val iterator = fromViews.iterator()

            if (!iterator.hasNext()) return null

            val stack = mutableListOf<KordNode>()
            val currentNode = { stack.lastOrNull() }

            for (view in iterator) {
                val prio = randomProvider()
                var leftChild: KordNode? = null

                while (true) {
                    val currentNode = currentNode()?.takeIf { it.prio < prio } ?: break
                    stack.removeLast()

                    leftChild = currentNode.copy(right = leftChild)
                }

                stack.add(KordNode(view, prio, left = leftChild))
            }

            return stack.reduceRight { parent, right -> parent.copy(right = right) }
        }

        val KordNode?.codepoints: Int get() = this?.codepoints ?: 0
        val KordNode?.newlines: Int get() = this?.newlines ?: 0
        val KordNode?.length: Int get() = this?.length ?: 0

        internal fun KordNode?.mergeRight(right: KordNode?): KordNode? {
            return when {
                this == null -> right
                right == null -> this
                else -> this.mergeRight(right)
            }
        }

        fun joinSeam(
            left: KordNode?,
            right: KordNode?,
            allowCompaction: Boolean = true,
        ): KordNode? {
            if (left == null) return right
            if (right == null) return left

            val lastLeftView = left.lastBuf
            val firstRightView = right.firstBuf

            if (
                lastLeftView.buffer === firstRightView.buffer
                    && lastLeftView.endIndexExclusive == firstRightView.startIndex
            ) {
                // TODO:
                //     - This unnecessarily re-calculates the newlines and codepoints of the left node in linear time.
                //       This could be calculated in constant time using just the correction factor from the seam
                val left = left.withLastBuffer(lastLeftView.buffer[lastLeftView.startIndex..<firstRightView.endIndexExclusive])
                val right = right.takeAfterInclusive(firstRightView.length)

                return left.mergeRight(right)
            } else if (
                allowCompaction
                    && lastLeftView.buffer.configuration.shouldCombineCopying(lastLeftView.length, firstRightView.length)
            ) {
                val (left, leftAte) = left.insertAtEnd(firstRightView.toString())
                val right = right.takeAfterInclusive(firstRightView.length)

                check(leftAte == firstRightView.length) { "Left did not consume all of right's first buffer" }

                return left.mergeRight(right)
            }

            return left.mergeRight(right)
        }
    }

    init {
        require(buff.isNotEmpty()) { "Node buffer must not be empty" }
    }


    val length = left.length + buff.length + right.length
    val contentStart = left.length
    val contentEnd = contentStart + buff.length

    val last: Char get() = right?.last ?: buff.last()
    val first: Char get() = left?.first ?: buff.first()
    val edgeChars: Pair<Char, Char> get() = first to last

    val firstBuf: NodeBuffer.View get() = left?.firstBuf ?: buff
    val lastBuf: NodeBuffer.View get() = right?.lastBuf ?: buff

    val codepoints: Int by lazy {
        buff.buffer.configuration.accumulateCodepoint(
            left = left.codepoints to left?.last,
            middle = contentCodepoints to (buff.first() to buff.last()),
            right = right.codepoints to right?.first,
        )
    }

    val newlines: Int by lazy {
        buff.buffer.configuration.accumulateLe(
            left = left.newlines to left?.last,
            middle = contentNewlines to (buff.first() to buff.last()),
            right = right.newlines to right?.first,
        )
    }

    val charsSinceLastContentNewline: Int? by lazy {
        val lastIdxInContent = buff.indexOfLast {
            buff.buffer.configuration.isNewline(it)
        }

        when (lastIdxInContent) {
            -1 -> null
            else -> buff.length - lastIdxInContent - 1
        }
    }

    val charsSinceLastNewline: Int? by lazy {
        // If the right node contains a newline, use that value
        right?.charsSinceLastNewline
            // Otherwise, if this node has a trailing section to count use that + the full size of right
            ?: charsSinceLastContentNewline?.plus(right.length)
            // Otherwise, if the left node has a trailing section to count use that
            ?: left?.charsSinceLastNewline?.plus(buff.length + right.length)
    }

    val halfCharsSinceLastNewline: Int?
        get() = charsSinceLastContentNewline
            ?: left?.charsSinceLastNewline?.plus(buff.length)

    private val lazyTextHash = lazy {
        /** The hash of this text followed by [length] more chars with the hash [next] */
        fun Int.thenHash(next: Int, length: Int) = this * hashFactorForLength(length) + next

        (left?.textHash ?: 0)
            .thenHash(contentHash.value, buff.length)
            .thenHash(right?.textHash ?: 0, right.length)
    }

    /**
     * Hash of all text in this tree, which does not depend on how that text is split into nodes.
     *
     * This has the same value as [String.hashCode] on the JVM: every char is multiplied by [HASH_PRIME] once for each
     * char after it. Hashes for two pieces of text can be joined by doing the same to the whole of the first hash, so
     * the hashes of unchanged subtrees are re-used after an edit.
     */
    val textHash: Int by lazyTextHash

    /** Whether [textHash] is already calculated. */
    val hasTextHash: Boolean get() = lazyTextHash.isInitialized()

    operator fun get(index: Int): Char = when {
        index < contentStart -> left!![index]
        index >= contentEnd -> right!![index - contentEnd]
        else -> buff[index - contentStart]
    }

    /** Non-empty chunks for the part of the text within [range], which must be in bounds. */
    fun chunks(range: IntRange = 0..<length): Iterable<KordChunk> {
        suspend fun SequenceScope<KordChunk>.yieldChunks(node: KordNode?, nodeStart: Int) {
            // Skip entire subtrees outside the range
            if (node == null || nodeStart > range.last || nodeStart + node.length <= range.first) return

            yieldChunks(node.left, nodeStart)

            val contentStart = nodeStart + node.contentStart
            val contentEnd = nodeStart + node.contentEnd

            val start = maxOf(contentStart, range.first)
            val end = minOf(contentEnd, range.last + 1)

            if (start < end) yield(
                KordChunkImpl(
                    node.buff.subSequence(start - contentStart, end - contentStart),
                    start..<end,
                )
            )

            yieldChunks(node.right, contentEnd)
        }

        return Iterable { iterator { yieldChunks(this@KordNode, 0) } }
    }

    fun takeBefore(index: Int): KordNode? {
        return when {
            index !in 0..length -> throw IndexOutOfBoundsException("Cannot takeBefore index $index, NodeBuffer.View is length $length")

            index == 0 -> null
            index == length -> this

            index <= contentStart -> left?.takeBefore(index)

            index <= contentEnd -> copy(
                buff = buff.subSequence(0, index - contentStart),
                right = null,
            )

            else -> copy(
                right = right!!.takeBefore(index - contentEnd),
            )
        }
    }

    fun takeAfterInclusive(index: Int): KordNode? {
        return when {
            index !in 0..length -> throw IndexOutOfBoundsException("Cannot takeAfter index $index, NodeBuffer.View is length $length")

            index == 0 -> this
            index == length -> null

            index <= contentStart -> copy(
                left = left?.takeAfterInclusive(index),
            )

            index < contentEnd -> {
                val buff = this.buff.subSequence(index - contentStart, this@KordNode.buff.length)

                copy(
                    buff = buff,
                    left = null,
                )
            }

            else -> right?.takeAfterInclusive(index - contentEnd)
        }
    }

    fun split(index: Int): Pair<KordNode?, KordNode?> {
        return when {
            index !in 0..length -> throw IndexOutOfBoundsException("Cannot split at index $index, NodeBuffer.View is length $length")

            index == 0 -> null to this
            index == length -> this to null

            index <= contentStart -> {
                val (leftSplit, rightSplit) = left!!.split(index)
                leftSplit to copy(left = rightSplit)
            }

            index < contentEnd -> {
                val leftBuff = buff.subSequence(0, index - contentStart)
                val rightBuff = buff.subSequence(index - contentStart, buff.length)

                val newLeft = copy(
                    buff = leftBuff,
                    right = null,
                )

                val newRight = copy(
                    buff = rightBuff,
                    left = null,
                )

                newLeft to newRight
            }

            else -> {
                val (leftSplit, rightSplit) = right!!.split(index - contentEnd)
                copy(right = leftSplit) to rightSplit
            }
        }
    }

    fun mergeRight(right: KordNode): KordNode {
        return if (prio >= right.prio) copy(right = this.right.mergeRight(right))
        else right.copy(left = this.mergeRight(right.left))
    }

    fun copy(
        left: KordNode? = this.left,
        right: KordNode? = this.right,

        prio: Int = this.prio,
        buff: NodeBuffer.View = this.buff,
        contentNewlines: Int = if (buff === this.buff) this.contentNewlines else buff.buffer.configuration.countNewlines(null, buff),
        contentCodepoints: Int = if (buff === this.buff) this.contentCodepoints else buff.buffer.configuration.countCodepoints(null, buff),
    ): KordNode {
        return KordNode(
            buff = buff,
            left = left,
            right = right,
            prio = prio,
            contentNewlines = contentNewlines,
            contentCodepoints = contentCodepoints,
            contentHash = if (buff === this.buff) this.contentHash else lazy { buff.hashCode() },
        )
    }

    fun withLastBuffer(newBuffView: NodeBuffer.View): KordNode =
        right?.withLastBuffer(newBuffView)?.let { copy(right = it) }
            ?: copy(buff = newBuffView)

    fun insertAtEnd(
        content: String,
        startIndex: Int = 0,
        endIndexExclusive: Int = content.length
    ): Pair<KordNode, Int> {
        if (content.isEmpty()) return this to 0

        right?.insertAtEnd(content, startIndex, endIndexExclusive)
            ?.let { (newRight, consumed) -> return copy(right = newRight) to consumed }

        val requestLen = endIndexExclusive - startIndex

        val lengthToAdd = when {
            buff.remainingCapacity >= requestLen -> requestLen
            else -> minOf(buff.remainingCapacity, requestLen)
        }

        val newContentLines = contentNewlines + buff.buffer.configuration
            .countNewlines(
                buff.last(),
                content,
                startIndex,
                startIndex + lengthToAdd,
            )

        val newContentCodepoints = contentCodepoints + buff.buffer.configuration
            .countCodepoints(
                buff.last(),
                content,
                startIndex,
                startIndex + lengthToAdd,
            )

        return copy(
            buff = buff.tryGrow(
                content,
                startIndex = startIndex,
                endIndexExclusive = startIndex + lengthToAdd
            )!!,
            contentNewlines = newContentLines,
            contentCodepoints = newContentCodepoints,
        ) to lengthToAdd
    }
}

