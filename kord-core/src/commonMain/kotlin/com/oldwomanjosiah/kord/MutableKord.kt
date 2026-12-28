package com.oldwomanjosiah.kord

/**
 * Receiver for multi-edit receiver from [EditableKord.edit]
 */
public interface MutableKord: Kord, EditableKord<MutableKord, Nothing> {
    /**
     * Multi-edit within a Multi-Edit scope is not permitted, due to the tracking requirements.
     */
    override fun edit(block: Nothing.() -> Unit): MutableKord
}