package com.oldwomanjosiah.kord

import com.oldwomanjosiah.kord.internal.KordImpl
import com.oldwomanjosiah.kord.internal.KordImpl2
import com.oldwomanjosiah.kord.internal.KordNode2
import com.oldwomanjosiah.kord.internal.PersistentKordImpl
import kotlin.random.Random

/**
 * Create a new `Kord` with the concatenated values provided. Components in `of` do not correspond directly to
 * [Kord.chunks].
 *
 * This overload uses a standard [Random] instance, seeded with the global instance of itself. This is not
 * secure against DOS attacks, so it should not be used with untrusted input.
 */
fun kordOf(
    vararg of: String,
    config: KordConfig = KordConfig.Default,
): Kord {
    val seededRandom = Random(Random.nextLong())

    return kordOf(
        of = of,
        config = config,
        randomProvider = seededRandom::nextInt,
    )
}

/**
 * Create a new `Kord` with the concatenated values provided. Components in `of` do not correspond directly to
 * [Kord.chunks].
 *
 * This overload is provided so that the randomness provider can be configured. When processing untrusted input,
 * the chosen source should be seeded using a cryptographic RNG implementation.
 *
 * @param randomProvider new random integer per-call
 */
fun kordOf(
    vararg of: String,
    config: KordConfig = KordConfig.Default,
    randomProvider: () -> Int,
): Kord = of.fold(KordImpl(randomProvider = randomProvider, config = config)) { impl, item -> impl.insert(item) }

/**
 * [kordOf] for the [Kord2] implementation. Use [PersistentKord.track] to get a [TrackedKord].
 *
 * Internal until [Kord2] is ready to replace [Kord].
 */
internal fun kord2Of(
    vararg of: String,
    config: KordConfig = KordConfig.Default,
): PersistentKord {
    val seededRandom = Random(Random.nextLong())

    return kord2Of(
        of = of,
        config = config,
        randomProvider = seededRandom::nextInt,
    )
}

/**
 * [kordOf] for the [Kord2] implementation, with a configurable source of randomness.
 *
 * @param randomProvider new random integer per-call. The kord keeps hold of this and uses it for later edits.
 */
internal fun kord2Of(
    vararg of: String,
    config: KordConfig = KordConfig.Default,
    randomProvider: () -> Int,
): PersistentKord = PersistentKordImpl(
    KordImpl2(
        configuration = config,
        root = KordNode2.createBulk(config, of.asList(), randomProvider),
        randomProvider = randomProvider,
    )
)
