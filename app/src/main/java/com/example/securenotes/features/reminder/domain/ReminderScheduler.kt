package com.example.securenotes.features.reminder.domain

/** Asks the phone to wake the app at a reminder's time. */
interface ReminderScheduler {
    /** Replaces what was scheduled for this reminder, if anything. A time in the past fires right away. */
    fun schedule(reminderId: Int, at: Long)

    fun cancel(reminderId: Int)

    /** `false` when the phone only allows approximate times, so a reminder may come late (minutes, more for a far-off time). */
    val isExactTimeAllowed: Boolean
}
