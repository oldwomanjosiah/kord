package com.oldwomanjosiah.kord

interface MutableKord: Kord2, EditableKord<MutableKord> {
    fun track(): TrackedKord
}
