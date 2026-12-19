package com.oldwomanjosiah.kord

interface TrackedKord: Kord2, EditableKord<Pair<SourceMap, TrackedKord>> {
    fun untrack(): MutableKord
}
