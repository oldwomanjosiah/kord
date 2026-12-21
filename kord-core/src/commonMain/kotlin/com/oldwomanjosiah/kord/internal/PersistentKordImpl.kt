package com.oldwomanjosiah.kord.internal

import com.oldwomanjosiah.kord.Kord2
import com.oldwomanjosiah.kord.MutableKord
import com.oldwomanjosiah.kord.PersistentKord
import kotlin.jvm.JvmInline

@JvmInline
internal value class PersistentKordImpl(
    val delegate: KordImpl2
): Kord2 by delegate, PersistentKord {
    override fun edit(block: MutableKord.() -> Unit) = delegate.editUntrack(block)
    override fun track() = TrackedKordImpl(delegate)
}
