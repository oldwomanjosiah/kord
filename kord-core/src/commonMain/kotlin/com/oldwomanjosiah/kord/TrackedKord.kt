package com.oldwomanjosiah.kord

/**
 * Kord which tracks source position mappings through edits.
 */
public interface TrackedKord: Kord, EditableKord<Pair<SourceMap, TrackedKord>, MutableKord> {
    /**
     * Revert to an untracked [PersistentKord], skipping the production of [SourceMap]s.
     */
    public fun untrack(): PersistentKord
}
