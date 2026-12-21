package com.oldwomanjosiah.kord

/**
 * Core Rope data-structure implementation.
 *
 * This only covers reading. See [EditableKord] for the edits supported by [PersistentKord], [TrackedKord] and
 * [MutableKord].
 *
 * ### Equality & Hashing
 *
 * Immutable kords ([PersistentKord] and [TrackedKord]) are equal when their text is, regardless of how it is stored or
 * configured. They are never equal to a [String] or any other [CharSequence], or to a [MutableKord].
 *
 * Checking equality is `O(n)` in the worst case, but any structure shared between the two is skipped. This makes it much
 * cheaper to compare a kord with the result of editing it. Hashes also cost `O(n)` the first time, but are cached
 * within the structure, so an edited kord only needs to hash the parts which changed.
 *
 * @see kordOf constructor
 */
interface Kord: CharSequence {
    val configuration: KordConfig

    fun isEmpty(): Boolean

    /**
     * Represents the total number of lines in this kord.
     *
     * This is not necessarily the same as the number of line-ending characters, as `\r\n` is a single line ending,
     * and the last line may not have a line ending at all. The counting is determined by the [KordConfig.lineEndings] setting.
     */
    val lines: Int

    /**
     * Number of visible characters in this kord. This is not necessarily the same as [length], as some characters may be
     * surrogate pairs (like emoji).
     */
    val codepoints: Int

    fun positionToIndex(position: Position): Int
    fun indexToPosition(index: Int): Position

    /**
     * Iterate over the currently stored chunks within [charRange]. These directly correspond to the internal structure,
     * but provide no guarantees about that structure other than that it is iterable here.
     *
     * ```
     * val fullString = kord.chunks().joinToString("") { it.contents }
     * ```
     */
    fun chunks(charRange: IntRange = indices): Iterable<KordChunk>
}

