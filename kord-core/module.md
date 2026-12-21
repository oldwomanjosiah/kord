# Module kord-core

Immutable Rope/Cord Implementation for Kotlin.

# Package com.oldwomanjosiah.kord

Immutable Rope/Cord Implementation for Kotlin.

This package contains the primary implementations for Kord, accessed through [kordOf] overloads.
These produce [PersistentKord] instances, which you can edit with the methods present on [EditableKord].
If you need to keep track of changing indices over time, please see [PersistentKord.track] and [TrackedKord] for more information.
