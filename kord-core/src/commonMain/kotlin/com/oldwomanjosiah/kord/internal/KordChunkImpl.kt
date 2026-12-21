package com.oldwomanjosiah.kord.internal

import com.oldwomanjosiah.kord.KordChunk

internal data class KordChunkImpl(
    override val contents: NodeBuffer.View,
    override val contentsRange: IntRange,
): KordChunk
