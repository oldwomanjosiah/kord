package com.oldwomanjosiah.kord

import com.oldwomanjosiah.kord.internal.KordImpl
import com.oldwomanjosiah.kord.internal.KordNode
import com.oldwomanjosiah.kord.internal.PersistentKordImpl
import kotlin.random.Random

/**
 * Create a new `Kord` with the concatenated values provided. Components in `of` do not correspond directly to
 * [Kord.chunks]. Use [PersistentKord.track] to get a [TrackedKord].
 *
 * This overload uses a standard [Random] instance, seeded with the global instance of itself. This is not
 * secure against DOS attacks, so it should not be used with untrusted input.
 */
public fun kordOf(
    vararg of: String,
    config: KordConfig = KordConfig.Default,
): PersistentKord {
    val seededRandom = Random(Random.nextLong())

    return kordOf(
        of = of,
        config = config,
        randomProvider = seededRandom::nextInt,
    )
}

/**
 * Create a new `Kord` with the concatenated values provided. Components in `of` do not correspond directly to
 * [Kord.chunks]. Use [PersistentKord.track] to get a [TrackedKord].
 *
 * This overload is provided so that the randomness provider can be configured. When processing untrusted input,
 * the chosen source should be seeded using a cryptographic RNG implementation.
 *
 * @param randomProvider new random integer per-call. The kord keeps hold of this and uses it for later edits.
 */
public fun kordOf(
    vararg of: String,
    config: KordConfig = KordConfig.Default,
    randomProvider: () -> Int,
): PersistentKord = PersistentKordImpl(
    KordImpl(
        configuration = config,
        root = KordNode.createBulk(config, of.asList(), randomProvider),
        randomProvider = randomProvider,
    )
)
