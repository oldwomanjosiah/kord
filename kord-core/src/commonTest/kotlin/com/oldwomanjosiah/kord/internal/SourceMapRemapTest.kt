package com.oldwomanjosiah.kord.internal

import com.oldwomanjosiah.kord.SourceMap
import com.oldwomanjosiah.kord.kord2Of
import io.kotest.assertions.assertSoftly
import io.kotest.assertions.withClue
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.int
import io.kotest.property.checkAll
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

/**
 * [SourceMap.remapIndex] and [SourceMap.remapRange], on maps built straight from a list of edits.
 *
 * In the diagrams, the top row is the source and the bottom row is the result. `^` marks removed chars,
 * `|` marks an insertion point, and inserted chars are upper case.
 */
class SourceMapRemapTest {
    private fun insert(at: Int, length: Int) = SourceMapImpl.Edit(at..<at, length)
    private fun remove(range: IntRange) = SourceMapImpl.Edit(range, 0)
    private fun replace(range: IntRange, length: Int) = SourceMapImpl.Edit(range, length)

    /** The kords are only carried along by the map, never read, so they are left empty. */
    private fun mapOf(vararg edits: SourceMapImpl.Edit): SourceMap =
        SourceMapImpl(kord2Of(), kord2Of(), edits.toList())

    private fun SourceMap.assertIndices(vararg expected: Pair<Int, Int>) = assertSoftly {
        for ((source, result) in expected) withClue("index $source") { remapIndex(source) shouldBe result }
    }

    /** Compares the ends, as all empty [IntRange]s are equal to each other wherever they are. */
    private fun assertRange(actual: IntRange?, expected: IntRange) {
        actual.shouldNotBeNull()
        (actual.first to actual.last) shouldBe (expected.first to expected.last)
    }

    // --- remapIndex -------------------------------------------------------

    /**
     * ```
     * index   0 1 2 3
     * source  a b c d
     * result  a b c d
     * ```
     */
    @Test
    fun `no edits leave indices alone`() {
        mapOf().assertIndices(0 to 0, 3 to 3)
    }

    /**
     * ```
     * index   0 1 2 3 4 5 6 7 8
     * source  a b c d e f
     *         |
     * result  X Y Z a b c d e f
     * ```
     */
    @Test
    fun `insert at the start shifts every index`() {
        mapOf(insert(0, 3)).assertIndices(0 to 3, 1 to 4, 2 to 5, 5 to 8)
    }

    /**
     * ```
     * index   0 1 2 3 4 5 6 7
     * source  a b c d e f
     *             |
     * result  a b X Y c d e f
     * ```
     */
    @Test
    fun `insert in the middle shifts from the insertion point on`() {
        mapOf(insert(2, 2)).assertIndices(0 to 0, 1 to 1, 2 to 4, 3 to 5, 5 to 7)
    }

    /**
     * ```
     * index   0 1 2 3 4
     * source  a b c
     *               |
     * result  a b c X Y
     * ```
     */
    @Test
    fun `insert at the end shifts nothing before it`() {
        mapOf(insert(3, 2)).assertIndices(0 to 0, 1 to 1, 2 to 2)
    }

    /**
     * ```
     * index   0 1 2 3 4 5 6 7
     * source  a b c d e f g h
     *             ^ ^ ^
     * result  a b f g h
     * ```
     */
    @Test
    fun `remove shifts later indices back by the whole removed length`() {
        mapOf(remove(2..4)).assertIndices(0 to 0, 1 to 1, 5 to 2, 6 to 3, 7 to 4)
    }

    /**
     * ```
     * index   0 1 2 3
     * source  a b c d
     *           ^
     * result  a c d
     * ```
     */
    @Test
    fun `remove of a single char shifts later indices back by one`() {
        mapOf(remove(1..1)).assertIndices(0 to 0, 2 to 1, 3 to 2)
    }

    /**
     * `c`, `d` and `e` all land where the removed text used to be, which is now `f`.
     *
     * ```
     * index   0 1 2 3 4 5 6 7
     * source  a b c d e f g h
     *             ^ ^ ^
     * result  a b f g h
     * ```
     */
    @Test
    fun `indices inside removed text move to where it was`() {
        mapOf(remove(2..4)).assertIndices(2 to 2, 3 to 2, 4 to 2)
    }

    /**
     * ```
     * index   0 1 2 3 4 5 6 7
     * source  a b c d e f g h
     *             ^ ^ ^
     * result  a b X f g h
     * ```
     */
    @Test
    fun `shorter replacement shifts back and clamps to the end of the new text`() {
        mapOf(replace(2..4, 1)).assertIndices(
            1 to 1,
            // Inside: `c` lines up with `X`, and the rest are past the end of it
            2 to 2, 3 to 3, 4 to 3,
            // After
            5 to 3, 6 to 4, 7 to 5,
        )
    }

    /**
     * ```
     * index   0 1 2 3 4 5 6 7
     * source  a b c d e f
     *             ^ ^
     * result  a b W X Y Z e f
     * ```
     */
    @Test
    fun `longer replacement shifts forward and keeps offsets inside`() {
        mapOf(replace(2..3, 4)).assertIndices(1 to 1, 2 to 2, 3 to 3, 4 to 6, 5 to 7)
    }

    /**
     * ```
     * index   0 1 2 3 4 5
     * source  a b c d e f
     *             ^ ^
     * result  a b X Y e f
     * ```
     */
    @Test
    fun `replacement of equal length moves nothing`() {
        mapOf(replace(2..3, 2)).assertIndices(0 to 0, 1 to 1, 2 to 2, 3 to 3, 4 to 4, 5 to 5)
    }

    // --- several edits ----------------------------------------------------

    /**
     * The second edit is placed using the indices left by the first, not those of the source.
     *
     * ```
     * index   0 1 2 3 4 5 6 7
     * source  a b c d e f
     *         |
     * step 1  X Y a b c d e f
     *               ^ ^
     * result  X Y a d e f
     * ```
     */
    @Test
    fun `each edit applies to the result of the one before`() {
        mapOf(insert(0, 2), remove(3..4)).assertIndices(0 to 2, 3 to 3, 4 to 4, 5 to 5)
    }

    /**
     * ```
     * index   0 1 2 3 4 5 6 7
     * source  a b c d e f g h
     *           ^ ^
     * step 1  a d e f g h
     *               |
     * step 2  a d e X Y f g h
     *                     ^
     * result  a d e X Y f Z h
     * ```
     */
    @Test
    fun `remove then insert then replace`() {
        mapOf(remove(1..2), insert(3, 2), replace(6..6, 1))
            .assertIndices(0 to 0, 3 to 1, 4 to 2, 5 to 5, 7 to 7)
    }

    /**
     * ```
     * index   0 1 2 3 4 5
     * source  a b c d
     *           |
     * step 1  a X Y b c d
     *           ^ ^
     * result  a b c d
     * ```
     */
    @Test
    fun `an insert and its undo cancel out`() {
        mapOf(insert(1, 2), remove(1..2)).assertIndices(0 to 0, 1 to 1, 2 to 2, 3 to 3)
    }

    /**
     * Applies random edits to a list of source indices (`null` for an inserted char), so wherever a source
     * index ends up in the list is where the map must send it.
     *
     * ```
     * source  0 1 2 3 4 5
     *           ^ ^            replace(1..2, 1)
     * step 1  0 . 3 4 5
     *                 |        insert(4, 2)
     * result  0 . 3 4 . . 5    so 0 -> 0, 3 -> 2, 4 -> 3, 5 -> 6
     * ```
     */
    @Test
    fun `surviving chars are found after random edits`() = runTest {
        checkAll(Arb.int(0..20), editOps(plainChunk, 0..12)) { sourceLength, ops ->
            val model = MutableList<Int?>(sourceLength) { it }

            val edits = ops.map { op ->
                val length = op.text.length

                val edit = when {
                    model.isEmpty() || op.seedB % 3 == 0 -> insert(op.position(model.size), length)
                    op.seedB % 3 == 1 -> remove(op.range(model.size))
                    else -> replace(op.range(model.size), length)
                }

                val at = edit.removedRange.first
                repeat(edit.removedRange.count()) { model.removeAt(at) }
                model.addAll(at, List(edit.insertedLength) { null })

                edit
            }

            val map = mapOf(*edits.toTypedArray())

            model.forEachIndexed { result, source ->
                if (source != null) withClue("index $source after $edits") { map.remapIndex(source) shouldBe result }
            }
        }
    }

    // --- remapRange -------------------------------------------------------

    /**
     * ```
     * index   0 1 2 3 4 5 6 7
     * range     [-]     [-]
     * source  a b c d e f g h
     *               ^ ^
     * result  a b c f g h
     * range     [-] [-]
     * ```
     */
    @Test
    fun `ranges beside a removal keep their length`() {
        val map = mapOf(remove(3..4))

        assertSoftly {
            for (truncate in listOf(false, true)) withClue("truncate = $truncate") {
                assertRange(map.remapRange(1..2, truncate), 1..2)
                assertRange(map.remapRange(5..6, truncate), 3..4)
            }
        }
    }

    /**
     * ```
     * index   0 1 2 3 4 5 6 7
     * range     [-----]
     * source  a b c d e f
     *               |
     * result  a b c X Y d e f
     * range     [---------]
     * ```
     */
    @Test
    fun `range grows around an insert inside it`() {
        assertRange(mapOf(insert(3, 2)).remapRange(1..4), 1..6)
    }

    /**
     * ```
     * index   0 1 2 3 4 5 6 7
     * range       [---]
     * source  a b c d e f
     *             |     |       (one map each)
     *
     * at 2    a b X Y c d e f
     * range           [---]
     *
     * at 5    a b c d e X Y f
     * range       [---]
     * ```
     */
    @Test
    fun `range does not take in inserts at its edges`() {
        assertRange(mapOf(insert(2, 2)).remapRange(2..4), 4..6)
        assertRange(mapOf(insert(5, 2)).remapRange(2..4), 2..4)
    }

    /**
     * ```
     * index   0 1 2 3 4 5 6 7
     * range     [---------]
     * source  a b c d e f g h
     *               ^ ^
     * result  a b c f g h
     * range     [-----]
     * ```
     */
    @Test
    fun `range shrinks around a removal inside it`() {
        assertRange(mapOf(remove(3..4)).remapRange(1..6, truncate = true), 1..4)
    }

    /**
     * Only `b` survives, so the range must not take in `f`.
     *
     * ```
     * index   0 1 2 3 4 5 6 7
     * range     [---]
     * source  a b c d e f g h
     *             ^ ^ ^
     * result  a b f g h
     * range     #
     * ```
     */
    @Test
    fun `truncated range drops a removed end`() {
        assertRange(mapOf(remove(2..4)).remapRange(1..3, truncate = true), 1..1)
    }

    /**
     * ```
     * index   0 1 2 3 4 5 6 7
     * range         [-----]
     * source  a b c d e f g h
     *             ^ ^ ^
     * result  a b f g h
     * range       [-]
     * ```
     */
    @Test
    fun `truncated range drops a removed start`() {
        assertRange(mapOf(remove(2..4)).remapRange(3..6, truncate = true), 2..3)
    }

    /**
     * ```
     * index   0 1 2 3 4 5 6 7
     * range       [---]            also 3..3, strictly inside
     * source  a b c d e f g h
     *             ^ ^ ^
     * result  a b f g h
     * range   (none)
     * ```
     */
    @Test
    fun `fully removed range has no result`() {
        val map = mapOf(remove(2..4))

        assertSoftly {
            map.remapRange(2..4) shouldBe null
            map.remapRange(3..3) shouldBe null
        }
    }

    /**
     * ```
     * index   0 1 2 3 4 5 6 7
     * range       [---]
     * source  a b c d e f g h
     *             ^ ^ ^
     * result  a b f g h
     * range       |                empty, at 2
     * ```
     */
    @Test
    fun `fully removed range truncates to an empty range where it was`() {
        assertRange(mapOf(remove(2..4)).remapRange(2..4, truncate = true), 2..<2)
    }

    /**
     * Neither edit removes the whole range, but together they do.
     *
     * ```
     * index   0 1 2 3 4 5
     * range     [---]
     * source  a b c d e f
     *           ^ ^
     * step 1  a d e f
     *           ^
     * result  a e f
     * range   (none)
     * ```
     */
    @Test
    fun `range removed over several edits has no result`() {
        mapOf(remove(1..2), remove(1..1)).remapRange(1..3) shouldBe null
    }

    /**
     * ```
     * index   0 1 2 3 4 5 6 7
     * range     [---]
     * range         [-----]
     * source  a b c d e f g h
     *             ^ ^ ^
     * result  a b f g h
     * range     #
     * range       [-]
     * ```
     */
    @Test
    fun `partly removed range is trimmed without truncate too`() {
        val map = mapOf(remove(2..4))

        assertRange(map.remapRange(1..3, truncate = false), 1..1)
        assertRange(map.remapRange(3..6, truncate = false), 2..3)
    }

    /**
     * ```
     * index   0 1 2 3 4 5 6 7 8
     * range       [---]
     * source  a b c d e f g h
     *             ^ ^ ^            (one map each)
     *
     * by 2    a b X Y f g h
     * range       [-]
     *
     * by 4    a b W X Y Z f g h
     * range       [-----]
     * ```
     */
    @Test
    fun `replaced range covers exactly the new text`() {
        assertSoftly {
            for (truncate in listOf(false, true)) withClue("truncate = $truncate") {
                assertRange(mapOf(replace(2..4, 2)).remapRange(2..4, truncate), 2..3)
                assertRange(mapOf(replace(2..4, 4)).remapRange(2..4, truncate), 2..5)
            }
        }
    }

    /**
     * The new text stands in for the removed part of the range, up to the same offset.
     *
     * ```
     * index   0 1 2 3 4 5 6 7
     * range     [---]
     * range         [---]
     * source  a b c d e f g h
     *             ^ ^ ^
     * result  a b X f g h
     * range     [-]
     * range         #
     * ```
     */
    @Test
    fun `partly replaced range covers the new text it overlaps`() {
        val map = mapOf(replace(2..4, 1))

        assertRange(map.remapRange(1..3), 1..2)
        assertRange(map.remapRange(3..5), 3..3)
    }

    /**
     * ```
     * index   0 1 2 3 4 5 6
     * range       [-]
     * source  a b c d e
     *             ^ ^
     * step 1  a b e
     *             |
     * result  a b X Y e
     * range   (none)
     * ```
     */
    @Test
    fun `inserting where a range was removed does not bring it back`() {
        mapOf(remove(2..3), insert(2, 2)).remapRange(2..3) shouldBe null
    }
}
