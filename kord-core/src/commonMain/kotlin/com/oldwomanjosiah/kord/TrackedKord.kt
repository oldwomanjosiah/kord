package com.oldwomanjosiah.kord

interface TrackedKord: Kord, EditableKord<Pair<SourceMap, TrackedKord>, MutableKord> {
    fun untrack(): PersistentKord
}
