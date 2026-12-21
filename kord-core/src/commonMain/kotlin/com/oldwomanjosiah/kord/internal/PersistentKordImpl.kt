package com.oldwomanjosiah.kord.internal

import com.oldwomanjosiah.kord.Kord
import com.oldwomanjosiah.kord.MutableKord
import com.oldwomanjosiah.kord.PersistentKord

// Not a value class, as those are not allowed to define their own equals
internal class PersistentKordImpl(
    val delegate: KordImpl
): Kord by delegate, PersistentKord {
    override fun edit(block: MutableKord.() -> Unit) = delegate.editUntrack(block)
    override fun track() = TrackedKordImpl(delegate)

    override fun equals(other: Any?): Boolean = delegate == other
    override fun hashCode(): Int = delegate.hashCode()
    override fun toString(): String = delegate.toString()
}
