package com.oldwomanjosiah.kord.internal

import com.oldwomanjosiah.kord.Kord2
import com.oldwomanjosiah.kord.KordConfig
import com.oldwomanjosiah.kord.MutableKord
import com.oldwomanjosiah.kord.Position

internal class MutableKordImpl(
    internal val tracking: Boolean = false,
    internal val originalKord: KordImpl2,
): Kord2, MutableKord {
    internal var currentRoot: KordImpl2 = originalKord


    override val length: Int get() = currentRoot.length
    override val configuration: KordConfig get() = currentRoot.configuration
    override val codepoints: Int get() = currentRoot.codepoints
    override val lines: Int get() = currentRoot.lines

    override fun isEmpty(): Boolean = currentRoot.isEmpty()
    override fun get(index: Int): Char = currentRoot[index]
    override fun subSequence(startIndex: Int, endIndex: Int): CharSequence = currentRoot.subSequence(startIndex, endIndex)
    override fun indexToPosition(index: Int): Position = currentRoot.indexToPosition(index)
    override fun positionToIndex(position: Position): Int = currentRoot.positionToIndex(position)

    override fun edit(block: Nothing.() -> Unit): Nothing {
        throw IllegalArgumentException("Cannot multi-edit kord with in-progress edits")
    }

    val edits = mutableListOf<SourceMapImpl.Edit>()
    val root get() = currentRoot.root
    val randomProvider get() = currentRoot.randomProvider

    override fun replace(charRange: IntRange, contents: String): MutableKord {
        val inserting = KordNode2.createBulk(configuration, listOf(contents), randomProvider)

        if (root == null) {
            if (!charRange.isEmpty() || charRange.first != 0)
                throw IndexOutOfBoundsException("Cannot replace range [${charRange.first}, ${charRange.last}] of empty Kord")

            currentRoot = KordImpl2(
                configuration,
                inserting,
                randomProvider,
            )

            @Suppress("EmptyRange")
            if (tracking) edits.add(SourceMapImpl.Edit(0..<0, contents.length))

            return this
        }

        if (
            charRange.first > charRange.last + 1
                || charRange.first < 0
                || charRange.last >= length
        ) throw IndexOutOfBoundsException("Cannot replace range [${charRange.first}, ${charRange.last}] of Kord with size $length")

        if (charRange.isEmpty()) {
            when (val at = charRange.first) {
                0 -> currentRoot = KordImpl2(
                    configuration,
                    KordNode2.joinSeam(inserting, root, false),
                    randomProvider
                )

                currentRoot.length -> currentRoot = KordImpl2(
                    configuration,
                    KordNode2.joinSeam(root, inserting, true),
                    randomProvider
                )

                else -> currentRoot = KordImpl2(
                    configuration,
                    root!!.split(at).let { (left, right) ->
                        KordNode2.joinSeam(
                            KordNode2.joinSeam(
                                left,
                                inserting,
                                true,
                            ),
                            right,
                            false
                        )
                    },
                    randomProvider
                )
            }

            if (tracking) edits.add(SourceMapImpl.Edit(charRange, contents.length))

            return this
        }

        val before = root!!.takeBefore(charRange.first)
        val after = root!!.takeAfterInclusive(charRange.last + 1)

        currentRoot = KordImpl2(
            configuration,
            KordNode2.joinSeam(
                KordNode2.joinSeam(
                    before,
                    inserting,
                    true
                ),
                after,
                false
            ),
            randomProvider,
        )

        if (tracking) edits.add(SourceMapImpl.Edit(charRange, contents.length))

        return this
    }

    override fun remove(charRange: IntRange): MutableKord = replace(charRange, "")
    override fun insert(at: Int, contents: String): MutableKord = replace(at..<at, contents)
    override fun insert(contents: String): MutableKord = replace(length..<length, contents)
}