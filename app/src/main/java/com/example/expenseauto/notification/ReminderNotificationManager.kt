package com.example.expenseauto.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.expenseauto.MainActivity
import com.example.expenseauto.NavTab
import com.example.expenseauto.core.data.repository.ReminderNotifier

class ReminderNotificationManager(private val context: Context) : ReminderNotifier {

    companion object {
        const val CHANNEL_ID = "review_reminders"
        const val NOTIFICATION_ID = 1001
        const val EXTRA_NAV_TAB = "extra_nav_tab"
    }

    init {
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Review Reminders",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Discreet reminders when transactions are pending your review"
                lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE
            }

            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    override fun notifyReviewNeeded(pendingCount: Int) {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_NAV_TAB, NavTab.PENDING_QUEUE.name)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Lock-screen discreet public notification (No financial amounts or merchants)
        val publicNotification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("ExpenseAuto")
            .setContentText("You have pending items to review.")
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        // Unlocked notification
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Transactions Pending Review")
            .setContentText("$pendingCount transactions are waiting in your review queue.")
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicNotification)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Permission POST_NOTIFICATIONS might not yet be granted by the user
        }
    }

    override fun cancelReviewReminder() {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }
}
