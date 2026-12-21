package com.oldwomanjosiah.kord

/**
 * One line of a [Kord], without its line ending.
 *
 * As a [CharSequence] this is the text of the line, so indices are columns. It is never equal to a [String], compare
 * with [contentEquals] or use [contents] instead.
 */
interface KordLine: CharSequence {
    val lineIdx: Int
    val contents: String

    /** Original location of this line in its source [Kord] */
    val contentsRange: IntRange
}
