package com.example.expenseauto

import android.app.Application
import com.example.expenseauto.di.AppContainer
import com.example.expenseauto.di.DefaultAppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ExpenseApplication : Application() {

    lateinit var container: AppContainer
        private set

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = DefaultAppContainer(this)

        applicationScope.launch {
            container.categoryRepository.seedDefaultCategoriesIfNeeded()
            container.accountRepository.seedDefaultAccountIfNeeded()

            // Purge any zero-amount promo items
            container.pendingTransactionRepository.purgeZeroAmountPendingItems()

            // Reconcile events interrupted by process kill or reboot (FT-403)
            val pendingRawIds = container.pendingTransactionRepository.getUnprocessedRawEventIds()
            for (id in pendingRawIds) {
                com.example.expenseauto.worker.ProcessRawEventWorker.enqueue(this@ExpenseApplication, id)
            }

            // Schedule daily review reminder nudge (FT-801/FT-802)
            com.example.expenseauto.worker.ReminderNudgeWorker.scheduleDaily(this@ExpenseApplication)
        }
    }
}
