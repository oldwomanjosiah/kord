package com.oldwomanjosiah.kord

/**
 * One line of a [Kord], without its line ending.
 *
 * As a [CharSequence] this is the text of the line, so indices are columns. It is never equal to a [String], compare
 * with [contentEquals] or use [contents] instead.
 */
public interface KordLine: CharSequence {
    public val lineIdx: Int
    public val contents: String

    /** Original location of this line in its source [Kord] */
    public val contentsRange: IntRange
}
