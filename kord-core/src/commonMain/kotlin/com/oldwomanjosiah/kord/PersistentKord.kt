package com.oldwomanjosiah.kord

/**
 * Main Kord Implementation.
 */
public interface PersistentKord: Kord, EditableKord<PersistentKord, MutableKord> {
    public fun track(): TrackedKord
}
