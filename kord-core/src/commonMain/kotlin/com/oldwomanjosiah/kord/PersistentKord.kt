package com.oldwomanjosiah.kord

/**
 * Main Kord Implementation.
 */
interface PersistentKord: Kord, EditableKord<PersistentKord, MutableKord> {
    fun track(): TrackedKord
}
