package com.oldwomanjosiah.kord

/**
 * Kord modification.
 *
 * @param T returned type for edit operations
 * @param M receiver for [edit]
 *
 * @see PersistentKord
 * @see TrackedKord
 * @see MutableKord multi-edit receiver for [PersistentKord] & [TrackedKord]'s [edit] implementation.
 */
public interface EditableKord<T, M: EditableKord<M, Nothing>> {
    /** Insert `contents` at `at`. */
    public fun insert(at: Int, contents: String): T = edit { insert(at, contents) }

    /** Insert `contents` at the end. */
    public fun insert(contents: String): T = edit { insert(contents) }

    /** Remove the chars within `charRange`. */
    public fun remove(charRange: IntRange): T = edit { remove(charRange) }

    /**
     * Remove any contents at `charRange` and replace it with `contents`. This is more efficient than calling [remove]
     * and [insert] in sequence.
     */
    public fun replace(charRange: IntRange, contents: String): T = edit { replace(charRange, contents) }

    /**
     * Perform multiple edits at once. Each edit applies to the result of the one before it, so later indices need to
     * account for the earlier edits.
     */
    public fun edit(
        block: M.() -> Unit
    ): T
}
