package com.oldwomanjosiah.kord.internal

import com.oldwomanjosiah.kord.Kord2
import com.oldwomanjosiah.kord.SourceMap

internal class SourceMapImpl(
    override val sourceKord: Kord2,
    override val resultKord: Kord2,
    val edits: List<Edit>
): SourceMap {
    data class Edit(
        val removedRange: IntRange,
        val insertedLength: Int,
    ) {
        fun remap(
            input: Int,
        ): Int = when {
            input >= removedRange.first -> if (input - removedRange.first < insertedLength) input else removedRange.first + insertedLength
            input > removedRange.last -> input - (removedRange.last - removedRange.first) + insertedLength
            else -> input
        }
    }

    override fun remapIndex(sourceIndex: Int): Int? =
        edits.fold(sourceIndex) { acc, it -> it.remap(acc) }

    override fun remapRange(
        sourceRange: IntRange,
        truncate: Boolean,
    ): IntRange? = remapIndex(sourceRange.first)!! .. remapIndex(sourceRange.last)!!
}