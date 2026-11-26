package com.example.securenotes.features.reminder.domain

import kotlinx.coroutines.flow.Flow

/** A reminder: a short text shown as a notification at a chosen time. It stands on its own, not on a note. */
data class Reminder(
    val id: Int,
    val text: String,
    /** When to remind, epoch millis. */
    val remindAt: Long,
    /** True once the phone showed its notification. */
    val isNotified: Boolean = false,
)

interface ReminderRepository {
    /** Every reminder, earliest first. */
    fun observeReminders(): Flow<List<Reminder>>

    suspend fun get(id: Int): Reminder?

    /** Reminders whose notification was not shown yet. */
    suspend fun notNotified(): List<Reminder>

    /** Returns the new reminder's id. */
    suspend fun add(text: String, remindAt: Long): Int

    /** A changed time makes the reminder due again. Returns `false` if it does not exist. */
    suspend fun update(id: Int, text: String, remindAt: Long): Boolean

    suspend fun markNotified(id: Int)

    suspend fun delete(id: Int)
}
