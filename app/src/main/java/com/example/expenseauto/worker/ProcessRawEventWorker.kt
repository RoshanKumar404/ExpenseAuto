package com.example.expenseauto.worker

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.expenseauto.ExpenseApplication
import com.example.expenseauto.core.common.AppResult
import java.util.concurrent.TimeUnit

/**
 * Worker responsible for durable asynchronous processing of raw notification events.
 * Executes on background threads with exponential backoff retries.
 */
class ProcessRawEventWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val rawEventId = inputData.getString(KEY_RAW_EVENT_ID) ?: return Result.failure()
        val app = applicationContext as? ExpenseApplication ?: return Result.failure()
        val repository = app.container.pendingTransactionRepository

        return when (val result = repository.processRawEvent(rawEventId)) {
            is AppResult.Success -> Result.success()
            is AppResult.Error -> {
                if (runAttemptCount < MAX_RETRIES) {
                    Result.retry()
                } else {
                    Result.failure()
                }
            }
        }
    }

    companion object {
        const val KEY_RAW_EVENT_ID = "raw_event_id"
        private const val MAX_RETRIES = 3

        /**
         * Enqueues durable unique background work for the given [rawEventId].
         */
        fun enqueue(context: Context, rawEventId: String) {
            val inputData = Data.Builder()
                .putString(KEY_RAW_EVENT_ID, rawEventId)
                .build()

            val workRequest = OneTimeWorkRequestBuilder<ProcessRawEventWorker>()
                .setInputData(inputData)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
                .build()

            WorkManager.getInstance(context)
                .enqueueUniqueWork(
                    "process_raw_event_$rawEventId",
                    ExistingWorkPolicy.KEEP,
                    workRequest
                )
        }
    }
}
