package com.oldwomanjosiah.kord

interface TrackedKord: Kord2, EditableKord<Pair<SourceMap, TrackedKord>, MutableKord> {
    fun untrack(): PersistentKord
}
