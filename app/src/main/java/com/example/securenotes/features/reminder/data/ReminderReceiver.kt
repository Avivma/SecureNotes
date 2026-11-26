package com.example.securenotes.features.reminder.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.securenotes.core.utils.L
import com.example.securenotes.features.reminder.domain.RescheduleRemindersUseCase
import com.example.securenotes.features.reminder.domain.TakeDueReminderUseCase
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Called by the phone at a reminder's time, and after a restart or an app
 * update (the phone forgets scheduled reminders then).
 */
class ReminderReceiver : BroadcastReceiver() {

    /** What the receiver needs from Hilt. This Hilt version cannot inject a receiver directly in this build. */
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Dependencies {
        fun takeDueReminder(): TakeDueReminderUseCase
        fun rescheduleReminders(): RescheduleRemindersUseCase
        fun notifier(): ReminderNotifier
    }

    override fun onReceive(context: Context, intent: Intent) {
        val dependencies = EntryPointAccessors.fromApplication(context.applicationContext, Dependencies::class.java)
        val reminderId = intent.getIntExtra(EXTRA_REMINDER_ID, NO_REMINDER)
        val action = intent.action
        // The work reads the database, so it runs off the main thread while the phone keeps the receiver alive.
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (action) {
                    ACTION_REMIND -> remind(reminderId, dependencies)
                    Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED ->
                        dependencies.rescheduleReminders().invoke()
                }
            } catch (e: Exception) {
                L.e("$TAG - $action failed: ${e.message}")
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun remind(reminderId: Int, dependencies: Dependencies) {
        val takeDueReminder = dependencies.takeDueReminder()
        val reminder = takeDueReminder(reminderId) ?: return
        // If it could not be shown (notifications are off), it is tried again at the next app start.
        if (dependencies.notifier().show(reminder)) takeDueReminder.markShown(reminderId)
    }

    companion object {
        const val ACTION_REMIND = "com.example.securenotes.action.REMIND"
        const val EXTRA_REMINDER_ID = "reminderId"
        private const val NO_REMINDER = 0
        private const val TAG = "ReminderReceiver"
    }
}
