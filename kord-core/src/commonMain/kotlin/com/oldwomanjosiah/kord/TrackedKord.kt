package com.oldwomanjosiah.kord

/**
 * Kord which tracks source position mappings through edits.
 */
public interface TrackedKord: Kord, EditableKord<Pair<SourceMap, TrackedKord>, MutableKord> {
    public fun untrack(): PersistentKord
}
