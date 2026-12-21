package com.oldwomanjosiah.kord

interface EditableKord<T, M: EditableKord<M, Nothing>> {
    fun insert(at: Int, contents: String): T = edit { insert(at, contents) }
    fun insert(contents: String): T = edit { insert(contents) }
    fun remove(charRange: IntRange): T = edit { remove(charRange) }
    fun replace(charRange: IntRange, contents: String): T = edit { replace(charRange, contents) }

    fun edit(
        block: M.() -> Unit
    ): T
}
