package com.example.expenseauto.service

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.expenseauto.ExpenseApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ExpenseNotificationListener : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        if (sbn == null) return

        val notification = sbn.notification ?: return

        // Skip ongoing notifications (e.g. media players) or group summaries
        if ((notification.flags and Notification.FLAG_ONGOING_EVENT) != 0) return
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val packageName = sbn.packageName ?: return
        val extras = notification.extras ?: return

        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()

        if (text.isNullOrEmpty()) return

        val app = applicationContext as? ExpenseApplication ?: return
        val activeBankIds = app.container.accountRepository.getEnabledBankIdsSync()
        val customRules = app.container.accountRepository.getCustomBankRulesSync()

        // Package allow-list & noise filter (FT-402): Filter by user's active bank selection & custom banks
        if (!com.example.expenseauto.parser.KnownBankRules.isAllowedSource(packageName, title, text, activeBankIds, customRules)) return

        val repo = app.container.pendingTransactionRepository

        serviceScope.launch {
            val rawId = repo.saveRawNotification(
                packageName = packageName,
                title = title,
                text = text,
                timestampMillis = sbn.postTime
            )
            if (rawId != null) {
                com.example.expenseauto.worker.ProcessRawEventWorker.enqueue(applicationContext, rawId)
            }
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        requestRebind(ComponentName(this, ExpenseNotificationListener::class.java))
    }

    companion object {
        fun isPermissionGranted(context: Context): Boolean {
            val enabledListeners = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ) ?: return false
            val componentName = ComponentName(context, ExpenseNotificationListener::class.java).flattenToString()
            return enabledListeners.contains(componentName)
        }

        fun openSettingsIntent(context: Context): Intent {
            return Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }
}
