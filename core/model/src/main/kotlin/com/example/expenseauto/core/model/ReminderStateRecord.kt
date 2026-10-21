package com.example.expenseauto.core.model

/**
 * State of the pending-queue threshold reminder machine.
 */
data class ReminderStateRecord(
    val id: Int = 1,
    val state: ReminderState,
    val lastNotifiedAt: Long?,
    val cooldownUntil: Long?
)
