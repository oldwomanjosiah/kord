package com.oldwomanjosiah.kord

interface PersistentKord: Kord, EditableKord<PersistentKord, MutableKord> {
    fun track(): TrackedKord
}
