package com.oldwomanjosiah.kord

import kotlin.jvm.JvmInline

/**
 * 0-indexed file position, packed for efficiency.
 *
 * Columns are counted in UTF-16 code units (Kotlin `Char`), not code points.
 */
@JvmInline
public value class Position @PublishedApi internal constructor(
    @PublishedApi
    internal val packed: Long,
) {
    public companion object {
        @Suppress("NOTHING_TO_INLINE")
        public inline infix fun Int.atColumn(column: Int): Position = Position(
            this.toLong() shl 32 or (column.toLong() and 0xFFFFFFFFL)
        )

        public val Zero: Position = Position(0L)
    }

    public val line: Int inline get() = (packed shr 32).toInt()
    public val column: Int inline get() = packed.toInt()

    public constructor(line: Int, column: Int): this((line.toLong() shl 32) or (column.toLong() and 0xFFFFFFFFL))

    override fun toString(): String = "Position(line=$line, column=$column)"
}
