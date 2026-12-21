package com.oldwomanjosiah.kord.internal

import com.oldwomanjosiah.kord.KordChunk

internal data class KordChunkImpl(
    override val contents: NodeBuffer.View,
    override val contentsRange: IntRange,
): KordChunk, CharSequence by contents {
    // Not included in the delegation, as toString is not a member of CharSequence
    override fun toString(): String = contents.toString()
}
