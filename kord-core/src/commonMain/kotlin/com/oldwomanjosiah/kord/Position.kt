package com.oldwomanjosiah.kord

import kotlin.jvm.JvmInline

/**
 * 0-indexed file position, packed for efficiency.
 *
 * Columns are counted in UTF-16 code units (Kotlin `Char`), not code points.
 */
@JvmInline
value class Position @PublishedApi internal constructor(
    @PublishedApi
    internal val packed: Long,
) {
    companion object {
        @Suppress("NOTHING_TO_INLINE")
        inline infix fun Int.atColumn(column: Int) = Position(
            this.toLong() shl 32 or (column.toLong() and 0xFFFFFFFFL)
        )

        val Zero = Position(0L)
    }

    val line: Int inline get() = (packed shr 32).toInt()
    val column: Int inline get() = packed.toInt()

    constructor(line: Int, column: Int): this((line.toLong() shl 32) or (column.toLong() and 0xFFFFFFFFL))

    override fun toString(): String = "Position(line=$line, column=$column)"
}
