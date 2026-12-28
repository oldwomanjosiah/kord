package com.oldwomanjosiah.kord

/**
 * Receiver for multi-edit receiver from [EditableKord.edit]
 */
public interface MutableKord: Kord, EditableKord<MutableKord, Nothing> {
    override fun edit(block: Nothing.() -> Unit): MutableKord
}