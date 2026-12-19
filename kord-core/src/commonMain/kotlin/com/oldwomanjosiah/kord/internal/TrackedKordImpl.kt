package com.oldwomanjosiah.kord

import kotlin.jvm.JvmInline

@JvmInline
internal value class TrackedKordImpl(
    val delegate: KordImpl2
): Kord2 by delegate, TrackedKord {
    override fun edit(block: MutableKord.() -> Unit) = delegate.editTracked(block)
    override fun untrack(): MutableKord = MutableKordImpl(delegate)
}
