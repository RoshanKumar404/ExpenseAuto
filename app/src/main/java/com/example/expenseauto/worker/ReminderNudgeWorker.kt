package com.example.expenseauto.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.expenseauto.ExpenseApplication
import java.util.concurrent.TimeUnit

/**
 * Periodic WorkManager worker that runs daily to check the review reminder state machine.
 * If the queue remains above the threshold (>= 4 pending) and the 24-hour cooldown has elapsed,
 * it re-arms the reminder notification.
 */
class ReminderNudgeWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? ExpenseApplication ?: return Result.failure()
        val reminderRepo = app.container.reminderStateRepository

        reminderRepo.checkAndUpdateReminderState()
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "daily_reminder_nudge_work"

        fun scheduleDaily(context: Context) {
            val workRequest = PeriodicWorkRequestBuilder<ReminderNudgeWorker>(24, TimeUnit.HOURS)
                .build()

            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(
                    WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    workRequest
                )
        }
    }
}
