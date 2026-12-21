package com.oldwomanjosiah.kord.internal

/**
 * True when both trees hold the same text, however it is split into nodes.
 *
 * Subtrees which are the same instance on both sides are skipped without looking inside of them, so comparing a tree
 * to an edited version of itself only visits the nodes around the edit.
 */
internal fun KordNode?.contentEquals(other: KordNode?): Boolean {
    if (this === other) return true
    if (this == null || other == null) return false
    if (length != other.length) return false

    // Only worth checking when we already have both, otherwise it costs more than comparing
    if (hasTextHash && other.hasTextHash && textHash != other.textHash) return false

    val ours = ContentCursor(this)
    val theirs = ContentCursor(other)

    while (!ours.isDone) {
        val ourTree = ours.tree
        val theirTree = theirs.tree

        when {
            ourTree != null && ourTree === theirTree -> {
                ours.skipTree()
                theirs.skipTree()
            }

            // Always open the larger one. A shared subtree starting here is then on top of both at the same time,
            // rather than being opened on one side before the other has reached it.
            ourTree != null && ourTree.length >= (theirTree?.length ?: 0) -> ours.openTree()
            theirTree != null -> theirs.openTree()

            else -> if (!ours.consumeMatching(theirs)) return false
        }
    }

    return true
}

/** Walks the text of a tree in order, while allowing whole subtrees to be skipped. */
private class ContentCursor(root: KordNode) {
    /** When [contentOnly] is set, this is only the buffer of [node] and not its children. */
    private class Entry(val node: KordNode, val contentOnly: Boolean)

    private val stack = mutableListOf(Entry(root, false))

    /** How much of the buffer on top of the stack has been consumed. */
    private var consumed = 0

    val isDone: Boolean get() = stack.isEmpty()

    /** The subtree which starts at the current location, or `null` when we are within a buffer. */
    val tree: KordNode? get() = stack.last().takeIf { !it.contentOnly }?.node

    fun skipTree() {
        stack.removeAt(stack.lastIndex)
    }

    fun openTree() {
        val node = stack.removeAt(stack.lastIndex).node

        node.right?.let { stack.add(Entry(it, false)) }
        stack.add(Entry(node, true))
        node.left?.let { stack.add(Entry(it, false)) }
    }

    /**
     * Compare as much as is available from the current buffer on both sides, and move past it.
     *
     * @return false if the text was different
     */
    fun consumeMatching(other: ContentCursor): Boolean {
        val ourBuff = stack.last().node.buff
        val theirBuff = other.stack.last().node.buff
        val count = minOf(ourBuff.length - consumed, theirBuff.length - other.consumed)

        val matches = ourBuff.sharesStorageAt(consumed, theirBuff, other.consumed)
            || ourBuff.regionMatches(consumed, theirBuff, other.consumed, count)

        advance(count)
        other.advance(count)

        return matches
    }

    private fun advance(count: Int) {
        consumed += count

        if (consumed == stack.last().node.buff.length) {
            stack.removeAt(stack.lastIndex)
            consumed = 0
        }
    }
}
