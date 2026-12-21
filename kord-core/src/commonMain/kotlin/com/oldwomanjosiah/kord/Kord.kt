package com.oldwomanjosiah.kord

/**
 * Core Rope data-structure implementation.
 *
 * ### Equality & Hashing
 *
 * Default implementation returned by [kordOf] has `O(n)` worst case time complexity for checking equality.
 * Hashes are cached, but also cost `O(n)`. Equality checking can be faster when comparing a `Kord` that is the
 * result of editing the other. Generally, these should be avoided.
 *
 * @see kordOf constructor
 */
interface Kord {
    /**
     * Total char length of this `Kord`
     */
    val length: Int

    /**
     * Is the kord empty?
     */
    fun isEmpty(): Boolean

    /**
     * Total count of lines in this `Kord`.
     */
    val lines: Int

    /**
     * Get the `Char` at `index`.
     */
    operator fun get(index: Int): Char

    /**
     * Remove and contents at `charRange` and replace it with `contents`.
     *
     * ```
     * val kord = kordOf("One", "Two", "Three")
     *
     * assertEq(
     *     // Chained call removes "Two" and inserts "One" in its place
     *     kord.remove(3..<6).insert(3, "One"),
     *
     *     // Single call to do both operations at once
     *     kord.replace(3..<6, "One"),
     * )
     * ```
     *
     * By combining the [remove] and [insert] operations with this function
     * is more efficient than calling them in sequence.
     */
    fun replace(charRange: IntRange, contents: String): Kord

    /**
     * Insert `contents` at `at`.
     */
    fun insert(at: Int, contents: String): Kord

    /**
     * Insert `contents` at the end of this `Kord`.
     */
    fun insert(contents: String): Kord

    /**
     * Remove the chars within `charRange`.
     */
    fun remove(charRange: IntRange): Kord

    /**
     * Get the char range for the line with `lineIdx`. This is zero based.
     */
    fun lineRange(lineIdx: Int): IntRange

    /**
     * Iterate over full lines contained in this buffer.
     */
    fun lines(lineRange: IntRange = 0 until lines): Iterable<KordLine>

    /**
     * Iterator over the current stored chunks. These directly correspond to the internal structure,
     * but provide no guarantees about that structure other than that it is iterable here.
     *
     * ```
     * val kord = kordOf(
     *     "Chunk One\n",
     *     "Chunk Two\n",
     *     "Chunk Three\n",
     *     "Chunk Four\n",
     * )
     *
     * val fullString = kord.chunks()
     *    .joinTo(StringBuffer(kord.length)) { it.contents }
     * ```
     */
    fun chunks(charRange: IntRange = 0 until length): Iterable<KordChunk>

    /**
     * A read-only [CharSequence] over [charRange], indexed from the start of the range.
     *
     * It reads from this kord, which is immutable, so later edits never show through it.
     */
    fun charSequence(charRange: IntRange = 0 until length): CharSequence

    /**
     * Perform multiple edits within [charRange] without creating intermediate `Kord`s for the whole structure.
     *
     * [block] runs on a kord holding only the region, indexed from 0, and whatever it returns replaces the
     * region. Its `offset` argument is where the region starts in this kord, so a position `at` in this kord
     * is `at - offset` inside the block.
     *
     * [block] must return a kord created by this library.
     */
    fun edit(
        charRange: IntRange,
        block: Kord.(offset: Int) -> Kord,
    ): Kord
}

/**
 * Represents the result of a single edit operation on a [Kord].
 */
interface SourceMap {
    val sourceKord: Kord2
    val resultKord: Kord2

    fun remapIndex(sourceIndex: Int): Int?

    /**
     * Get the range in [resultKord] that [sourceRange] ended up as.
     *
     * Removed text is trimmed from the range, and text that replaced or was inserted inside of it is included.
     *
     * If nothing is left of the range this returns `null`, or when [truncate] is set, an empty range at the position
     * where it used to be.
     */
    fun remapRange(sourceRange: IntRange, truncate: Boolean = false): IntRange?
}

interface Kord2: CharSequence {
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
}
