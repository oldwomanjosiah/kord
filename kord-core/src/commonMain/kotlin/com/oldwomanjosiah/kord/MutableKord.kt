package com.oldwomanjosiah.kord

/**
 * Receiver for multi-edit reciever from [EditableKord.edit]
 */
interface MutableKord: Kord, EditableKord<MutableKord, Nothing>