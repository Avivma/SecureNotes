package com.example.securenotes.features.reminder.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.securenotes.MainActivity
import com.example.securenotes.R
import com.example.securenotes.features.reminder.domain.Reminder
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Shows a reminder as a notification that opens the Reminders tab (after the fingerprint check). */
class ReminderNotifier @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val notifications = NotificationManagerCompat.from(context)

    /** `false` when the user turned notifications off for the app. */
    val canNotify: Boolean get() = notifications.areNotificationsEnabled()

    /**
     * Shows the reminder's text. On a locked screen that hides private content,
     * the text is hidden. Returns `false` if nothing was shown.
     */
    fun show(reminder: Reminder): Boolean {
        if (!canNotify) return false
        createChannel()
        val whenLocked = builder(reminder).setContentText(TEXT_WHEN_LOCKED).build()
        val notification = builder(reminder)
            .setContentText(reminder.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(reminder.text))
            .setPublicVersion(whenLocked)
            .build()
        return try {
            notifications.notify(reminder.id, notification)
            true
        } catch (e: SecurityException) {
            false
        }
    }

    fun dismiss(reminderId: Int) = notifications.cancel(reminderId)

    private fun builder(reminder: Reminder) = NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_clock)
        .setContentTitle(TITLE)
        .setWhen(reminder.remindAt)
        .setShowWhen(true)
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setCategory(NotificationCompat.CATEGORY_REMINDER)
        .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
        .setAutoCancel(true)
        .setContentIntent(openRemindersIntent(reminder.id))

    private fun openRemindersIntent(reminderId: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_OPEN_REMINDERS, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(
            context,
            reminderId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun createChannel() {
        val channel = NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_HIGH)
        notifications.createNotificationChannel(channel)
    }

    private companion object {
        const val CHANNEL_ID = "reminders"
        const val CHANNEL_NAME = "Reminders"
        const val TITLE = "Reminder"
        const val TEXT_WHEN_LOCKED = "Unlock to see it"
    }
}
