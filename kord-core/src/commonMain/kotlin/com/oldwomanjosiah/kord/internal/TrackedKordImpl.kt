package com.oldwomanjosiah.kord.internal

import com.oldwomanjosiah.kord.Kord2
import com.oldwomanjosiah.kord.MutableKord
import com.oldwomanjosiah.kord.PersistentKord
import com.oldwomanjosiah.kord.TrackedKord
import kotlin.jvm.JvmInline

@JvmInline
internal value class TrackedKordImpl(
    val delegate: KordImpl2
): Kord2 by delegate, TrackedKord {
    override fun edit(block: MutableKord.() -> Unit) = delegate.editTracked(block)
    override fun untrack(): PersistentKord = PersistentKordImpl(delegate)
}
