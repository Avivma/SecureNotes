package com.example.securenotes.features.reminder.data

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.securenotes.features.reminder.domain.ReminderScheduler
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Schedules reminders with the phone's alarm service; [ReminderReceiver] gets them. */
class AlarmReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) : ReminderScheduler {

    private val alarms = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    override val isExactTimeAllowed: Boolean
        get() = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()

    override fun schedule(reminderId: Int, at: Long) {
        val alarm = alarmIntent(reminderId)
        if (isExactTimeAllowed) {
            try {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarm)
                return
            } catch (e: SecurityException) {
                // The permission was taken away between the check and the call: fall back to an approximate time.
            }
        }
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarm)
    }

    override fun cancel(reminderId: Int) {
        alarms.cancel(alarmIntent(reminderId))
    }

    /** The same intent for the same reminder, so scheduling again replaces and cancelling finds it. */
    private fun alarmIntent(reminderId: Int): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java)
            .setAction(ReminderReceiver.ACTION_REMIND)
            .putExtra(ReminderReceiver.EXTRA_REMINDER_ID, reminderId)
        return PendingIntent.getBroadcast(
            context,
            reminderId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
