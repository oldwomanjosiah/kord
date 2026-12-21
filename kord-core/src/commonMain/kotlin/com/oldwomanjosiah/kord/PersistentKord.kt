package com.oldwomanjosiah.kord

interface PersistentKord: Kord2, EditableKord<PersistentKord, MutableKord> {
    fun track(): TrackedKord
}
