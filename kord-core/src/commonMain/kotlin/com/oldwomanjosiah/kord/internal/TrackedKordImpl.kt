package com.oldwomanjosiah.kord.internal

import com.oldwomanjosiah.kord.Kord
import com.oldwomanjosiah.kord.MutableKord
import com.oldwomanjosiah.kord.PersistentKord
import com.oldwomanjosiah.kord.TrackedKord

// Not a value class, as those are not allowed to define their own equals
internal class TrackedKordImpl(
    val delegate: KordImpl
): Kord by delegate, TrackedKord {
    override fun edit(block: MutableKord.() -> Unit) = delegate.editTracked(block)
    override fun untrack(): PersistentKord = PersistentKordImpl(delegate)

    override fun equals(other: Any?): Boolean = delegate == other
    override fun hashCode(): Int = delegate.hashCode()
    override fun toString(): String = delegate.toString()
}
