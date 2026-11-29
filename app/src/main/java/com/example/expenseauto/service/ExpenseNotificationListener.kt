package com.example.expenseauto.service

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.expenseauto.ExpenseApplication
import com.example.expenseauto.parser.KnownBankRules
import com.example.expenseauto.parser.TextNormalizer
import com.example.expenseauto.worker.ProcessRawEventWorker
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

        val title = extractTitle(extras)
        val text = extractBestNotificationText(extras)

        if (text.isNullOrBlank()) return

        val normalizedText = TextNormalizer.normalize(text)
        if (normalizedText.isBlank()) return

        val app = applicationContext as? ExpenseApplication ?: return
        val activeBankIds = app.container.accountRepository.getEnabledBankIdsSync()
        val customRules = app.container.accountRepository.getCustomBankRulesSync()

        if (!KnownBankRules.isAllowedSource(packageName, title, normalizedText, activeBankIds, customRules)) {
            return
        }

        val repo = app.container.pendingTransactionRepository
        val postTime = sbn.postTime.takeIf { it > 0L } ?: System.currentTimeMillis()

        serviceScope.launch {
            val rawId = repo.saveRawNotification(
                packageName = packageName,
                title = title,
                text = normalizedText,
                timestampMillis = postTime
            )
            if (rawId != null) {
                ProcessRawEventWorker.enqueue(applicationContext, rawId)
            }
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        requestRebind(ComponentName(this, ExpenseNotificationListener::class.java))
    }

    companion object {
        internal fun extractTitle(extras: Bundle): String? {
            val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()
            if (!title.isNullOrEmpty()) return title.take(200)
            val convTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.trim()
            if (!convTitle.isNullOrEmpty()) return convTitle.take(200)
            val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim()
            return subText?.takeIf { it.isNotEmpty() }?.take(200)
        }

        /**
         * Picks the fullest notification body across MessagingStyle EXTRA_MESSAGES, EXTRA_BIG_TEXT,
         * EXTRA_TEXT_LINES, and EXTRA_TEXT so SMS apps like Google Messages are never truncated.
         */
        @Suppress("DEPRECATION")
        internal fun extractBestNotificationText(extras: Bundle): String? {
            val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()
            val shortText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim()
            val linesText = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
                ?.mapNotNull { it?.toString()?.trim()?.takeIf(String::isNotEmpty) }
                ?.joinToString(" ")

            val latestMessageText = runCatching {
                val parcelables = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    extras.getParcelableArray(Notification.EXTRA_MESSAGES, Bundle::class.java)
                } else {
                    extras.getParcelableArray(Notification.EXTRA_MESSAGES)
                        ?.mapNotNull { it as? Bundle }
                        ?.toTypedArray()
                }
                parcelables?.lastOrNull()?.getCharSequence("text")?.toString()?.trim()
            }.getOrNull()

            return listOfNotNull(
                latestMessageText?.takeIf { it.isNotEmpty() },
                bigText?.takeIf { it.isNotEmpty() },
                linesText?.takeIf { it.isNotEmpty() },
                shortText?.takeIf { it.isNotEmpty() }
            ).maxByOrNull { it.length }
        }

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
