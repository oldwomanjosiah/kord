package com.oldwomanjosiah.kord.internal

import com.oldwomanjosiah.kord.Kord
import com.oldwomanjosiah.kord.KordConfig
import com.oldwomanjosiah.kord.internal.KordNode.Companion.mergeRight
import com.oldwomanjosiah.kord.kordOf
import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.bind
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.long
import io.kotest.property.arbitrary.map
import kotlin.random.Random
import kotlin.text.iterator

// ---------------------------------------------------------------------------
// Reference model
// ---------------------------------------------------------------------------

/** Independent oracle for [KordConfig.Lines.LSP]: only CRLF, CR and LF are line breaks. */
internal val lineBreak = Regex("\r\n|\r|\n")
internal fun String.refNewlines(): Int = lineBreak.findAll(this).count()

/** The `start..end` indices of every line, where `end` is the position directly before its line ending. */
internal fun String.refLines(): List<IntRange> {
    val breaks = lineBreak.findAll(this).map { it.range }.toList()
    val starts = listOf(0) + breaks.map { it.last + 1 }
    val ends = breaks.map { it.first } + length

    return starts.zip(ends) { start, end -> start..end }
}

/** Independent oracle for codepoints: a high surrogate directly followed by a low one counts once. */
internal fun String.refCodepoints(): Int = length - zipWithNext().count { (a, b) -> a.isHighSurrogate() && b.isLowSurrogate() }

internal fun String.debug() = buildString {
    append('"')
    for (c in this@debug) when (c) {
        '\n' -> append("\\n")
        '\r' -> append("\\r")
        '\t' -> append("\\t")
        else -> if (c.code < 0x20 || c.code in 0x7F..0xA0 || c == ' ' || c == ' ') {
            append("\\u").append(c.code.toString(16).padStart(4, '0'))
        } else append(c)
    }
    append('"')
}

// ---------------------------------------------------------------------------
// Public API helpers
// ---------------------------------------------------------------------------

internal fun kordOf(parts: List<String>, config: KordConfig = KordConfig.Default) =
    kordOf(*parts.toTypedArray(), config = config)

/** A kord whose chunks are exactly [chunks], in a tree shape chosen by [rng]. */
internal fun kordOfChunks(chunks: List<String>, rng: Random = Random(0)) =
    PersistentKordImpl(KordImpl(KordConfig.Default, build(chunks, rng), rng::nextInt))

private val Kord.root: KordNode?
    get() = when (this) {
        is KordImpl -> root
        is PersistentKordImpl -> delegate.root
        is TrackedKordImpl -> delegate.root
        is MutableKordImpl -> root
        else -> error("Unknown Kord implementation")
    }

/** Reads the text from the tree directly, independent of [Kord.get] and [Kord.chunks]. */
internal fun Kord.text(): String = root.text()

/** Checks [kord], and the values cached in its tree, against the expected [text]. */
internal fun assertKordMatches(kord: Kord, text: String) {
    withClue("kord expected to be ${text.debug()}") {
        kord.text() shouldBe text
        kord.toString() shouldBe text
        kord.length shouldBe text.length
        kord.isEmpty() shouldBe text.isEmpty()
        kord.lines shouldBe text.refNewlines() + 1
        kord.codepoints shouldBe text.refCodepoints()
        kord.root.assertAggregates()
    }
}

// ---------------------------------------------------------------------------
// Node helpers (for tests of internal structure)
// ---------------------------------------------------------------------------

internal fun KordNode?.text(): String = chunkTexts().joinToString("")

internal fun KordNode?.chunkTexts(): List<String> = allNodes().map { it.buff.toString() }

internal fun KordNode?.allNodes(): List<KordNode> =
    if (this == null) emptyList() else left.allNodes() + listOf(this) + right.allNodes()

/** Max-heap on priority: no child outranks its parent. */
internal fun KordNode?.isHeapOrdered(): Boolean =
    allNodes().all { node -> listOfNotNull(node.left, node.right).all { it.prio <= node.prio } }

/** Every node's cached aggregates are correct for the text of its own subtree. */
internal fun KordNode?.assertAggregates() {
    for (node in allNodes()) {
        val t = node.text()
        withClue("subtree ${t.debug()}") {
            node.length shouldBe t.length
            node.newlines shouldBe t.refNewlines()
            node.codepoints shouldBe t.refCodepoints()
            node.first shouldBe t.first()
            node.last shouldBe t.last()
        }
    }
}

/** A view over a fresh buffer holding exactly [s]. */
internal fun view(s: String, config: KordConfig = KordConfig.Default): NodeBuffer.View = NodeBuffer(config, s).view()

internal fun leaf(s: String, prio: Int) = KordNode(buff = view(s), prio = prio)

/** Hand-built node with explicit children, for exact shapes. */
internal fun node(s: String, prio: Int, left: KordNode? = null, right: KordNode? = null) =
    KordNode(buff = view(s), prio = prio, left = left, right = right)

/** Builds a treap whose in-order chunks are [chunks], via merge only. */
internal fun build(chunks: List<String>, rng: Random): KordNode? =
    chunks.fold(null as KordNode?) { acc, s -> acc.mergeRight(leaf(s, rng.nextInt())) }

// ---------------------------------------------------------------------------
// Generators
// ---------------------------------------------------------------------------

/** No CR. Includes whitespace and other line breaks. */
internal val plainChars = Arb.element('a', 'b', 'x', ' ', '\t', '\n', '\u000B', '\u0085', ' ', ' ')

/** Heavy on CR and LF so that CRLF pairs, including ones spanning chunks, are common. */
internal val crlfChars = Arb.element('a', 'b', ' ', '\r', '\n', '\r', '\n', ' ')

internal fun chunkOf(chars: Arb<Char>, sizes: IntRange) =
    Arb.list(chars, sizes).map { it.joinToString("") }

internal val plainChunk = chunkOf(plainChars, 1..8)
internal val crlfChunk = chunkOf(crlfChars, 1..8)

/** Unpaired and paired surrogates, so that pairs form and break at chunk boundaries. */
internal val surrogateChunk = chunkOf(Arb.element('a', '\uD83D', '\uDE00', '\uD83D', '\uDE00'), 1..8)

internal val anyString =
    chunkOf(Arb.element('a', ' ', '\r', '\n', '\u000B', '\u000C', '\u0085', ' ', ' '), 0..24)

internal val seed = Arb.long()

/** An edit whose position (and range, for removes and replaces) is chosen relative to the current length. */
internal data class Edit(val seedA: Int, val seedB: Int, val text: String) {
    /** An insertion point in `0..len`. */
    fun position(len: Int) = seedA % (len + 1)

    /** A non-empty range inside `0 until len`; requires `len > 0`. */
    fun range(len: Int): IntRange {
        val first = seedA % len
        val last = first + seedB % (len - first)
        return first..last
    }
}

internal fun editOps(chunk: Arb<String>, sizes: IntRange = 1..40) = Arb.list(
    Arb.bind(Arb.int(0..Int.MAX_VALUE), Arb.int(0..Int.MAX_VALUE), chunk) { a, b, s -> Edit(a, b, s) },
    sizes,
)
