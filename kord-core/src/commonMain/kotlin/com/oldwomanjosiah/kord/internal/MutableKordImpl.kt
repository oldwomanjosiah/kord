package com.oldwomanjosiah.kord

import kotlin.jvm.JvmInline

@JvmInline
internal value class MutableKordImpl(
    val delegate: KordImpl2
): Kord2 by delegate, MutableKord {
    override fun edit(block: MutableKord.() -> Unit) = delegate.editUntrack(block)
    override fun track() = TrackedKordImpl(delegate)
}
