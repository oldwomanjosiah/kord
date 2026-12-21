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
        private val insertedEnd get() = removedRange.first + insertedLength
        private val lengthChange get() = insertedLength - removedRange.count()

        /** Where the char at [input] ends up. Chars that were removed clamp to the end of the inserted text. */
        fun remap(
            input: Int,
        ): Int = when {
            input < removedRange.first -> input
            // Also covers every remaining index for a pure insert, as its removedRange ends before it starts
            input > removedRange.last -> input + lengthChange
            else -> minOf(input, insertedEnd)
        }

        /**
         * Where the exclusive end of a non-empty range ends up.
         *
         * Unlike [remap], text inserted exactly at [end] is outside the range, so it does not move the end.
         */
        fun remapEnd(
            end: Int,
        ): Int = when {
            end <= removedRange.first -> end
            end > removedRange.last -> end + lengthChange
            else -> minOf(end, insertedEnd)
        }
    }

    override fun remapIndex(sourceIndex: Int): Int? =
        edits.fold(sourceIndex) { acc, it -> it.remap(acc) }

    override fun remapRange(
        sourceRange: IntRange,
        truncate: Boolean,
    ): IntRange? {
        var start = sourceRange.first
        var end = maxOf(start, sourceRange.last + 1)

        for (edit in edits) {
            val wasEmpty = start == end

            start = edit.remap(start)
            // Once nothing is left of the range it is only a position, and later inserts can't grow it again
            end = if (wasEmpty) start else edit.remapEnd(end)
        }

        return when {
            start == end && !sourceRange.isEmpty() && !truncate -> null
            else -> start..<end
        }
    }
}
