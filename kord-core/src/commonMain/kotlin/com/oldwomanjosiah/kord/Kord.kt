package com.oldwomanjosiah.kord

/**
 * Persistent Rope
 *
 * This only covers reading. See [EditableKord] for the edits supported by [PersistentKord], [TrackedKord] and
 * [MutableKord].
 *
 * ### Accessing Contents
 *
 * When accessing the contents of a `Kord`, it is important to think about your access patterns. Internally, a Kord is
 * a tree structure, so indexing takes on average `O(log(n))`. This means that a naive loop iterating over the contents
 * character by character
 *
 * ```kolin
 * val contents = kordOf("Some Kord Contents")
 *
 * for (i in contents.indices)
 *     doSomething(contents[i])
 * ```
 *
 * would be `O(n * log(n))`.
 *
 * Facilities are provided to amortize these costs out, such as [chunks], which iterates over the internal structure
 * for a cumulative time complexity of `O(n)` on `contents.chunks().forEach { doSomethingWithChunk(it) }`.
 *
 * [lines] provides similar properties when you always need a full line at a time.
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
public interface Kord: CharSequence {
    public val configuration: KordConfig

    public fun isEmpty(): Boolean

    /**
     * Represents the total number of lines in this kord.
     *
     * This is not necessarily the same as the number of line-ending characters, as `\r\n` is a single line ending,
     * and the last line may not have a line ending at all. The counting is determined by the [KordConfig.lineEndings] setting.
     */
    public val lines: Int

    /**
     * Number of visible characters in this kord. This is not necessarily the same as [length], as some characters may be
     * surrogate pairs (like emoji).
     */
    public val codepoints: Int

    /**
     * Get the index of [position], which must be within the kord.
     *
     * The column may be directly after the last char of a line, but not inside or after its line ending.
     *
     * @see positionToIndexClamped for positions which are not known to be valid
     */
    public fun positionToIndex(position: Position): Int

    /**
     * Get the index of [position], or the closest valid one when it is out of bounds.
     *
     * A column past the end of its line is moved to the end of that line (before the line ending), as required by LSP.
     * A line past the end of the kord is moved to the end of the kord, since some clients use that to refer to the whole
     * document.
     */
    public fun positionToIndexClamped(position: Position): Int

    public fun indexToPosition(index: Int): Position

    /**
     * Get the char range of the 0-indexed [line], without its line ending. This is empty for a blank line.
     */
    public fun lineRange(line: Int): IntRange

    /**
     * Iterate over the 0-indexed lines in [lineRange]. Each line is only looked up when the iterator reaches it.
     */
    public fun lines(lineRange: IntRange): Iterable<KordLine>

    /**
     * Iterate over the currently stored chunks within [charRange]. These directly correspond to the internal structure,
     * but provide no guarantees about that structure other than that it is iterable here.
     *
     * ```
     * val fullString = kord.chunks().joinToString("")
     * ```
     */
    public fun chunks(charRange: IntRange = indices): Iterable<KordChunk>
}

