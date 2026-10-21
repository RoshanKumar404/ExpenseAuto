package com.example.expenseauto.core.data.repository

/**
 * Interface abstracting system notification dispatching for pending reviews.
 * Allows clean separation of data/domain logic from Android NotificationManager.
 */
interface ReminderNotifier {
    fun notifyReviewNeeded(pendingCount: Int)
    fun cancelReviewReminder()
}

class NoOpReminderNotifier : ReminderNotifier {
    override fun notifyReviewNeeded(pendingCount: Int) {}
    override fun cancelReviewReminder() {}
}
