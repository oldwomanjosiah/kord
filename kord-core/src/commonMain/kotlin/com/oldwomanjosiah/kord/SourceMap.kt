package com.oldwomanjosiah.kord

/**
 * Source location remapping resulting from a single edit on a [TrackedKord].
 *
 * @see PersistentKord.track
 * @see TrackedKord.edit
 */
public interface SourceMap {
    /** Kord that was edited to produce this `SourceMap` */
    public val sourceKord: Kord

    /** Kord that was created by the edit that produced this `SourceMap` */
    public val resultKord: Kord

    /**
     * Get the index in [resultKord] that the char at [sourceIndex] ended up at.
     *
     * If the char was removed, this is the same offset into the text that replaced it, or the position directly after
     * that text when it is too short (or there is none).
     */
    public fun remapIndex(sourceIndex: Int): Int

    /**
     * Get the range in [resultKord] that [sourceRange] ended up as.
     *
     * Removed text is trimmed from the range, and text that replaced or was inserted inside of it is included.
     *
     * If nothing is left of the range, the result is an empty range which starts at the position where it used to be.
     */
    public fun remapRange(sourceRange: IntRange): IntRange
}