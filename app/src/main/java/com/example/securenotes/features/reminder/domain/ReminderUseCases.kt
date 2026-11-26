package com.example.securenotes.features.reminder.domain

import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ObserveRemindersUseCase @Inject constructor(private val repository: ReminderRepository) {
    operator fun invoke(): Flow<List<Reminder>> = repository.observeReminders()
}

/**
 * Saves a new reminder ([id] `null`) or a changed one, and schedules it.
 *
 * A new time has to be in the future. An existing reminder may keep a time
 * that already passed (only its text is being corrected); it is then not
 * scheduled again.
 */
class SaveReminderUseCase @Inject constructor(
    private val repository: ReminderRepository,
    private val scheduler: ReminderScheduler,
) {
    enum class Result { SAVED, EMPTY_TEXT, TIME_PASSED, NOT_FOUND }

    suspend operator fun invoke(
        id: Int?,
        text: String,
        remindAt: Long,
        now: Long = System.currentTimeMillis(),
    ): Result {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return Result.EMPTY_TEXT

        val existing = id?.let { repository.get(it) ?: return Result.NOT_FOUND }
        val isTimeChanged = existing?.remindAt != remindAt
        if (isTimeChanged && remindAt <= now) return Result.TIME_PASSED

        val savedId = if (existing == null) {
            repository.add(cleanText, remindAt)
        } else {
            repository.update(existing.id, cleanText, remindAt)
            existing.id
        }
        if (isTimeChanged) scheduler.schedule(savedId, remindAt)
        return Result.SAVED
    }
}

class DeleteReminderUseCase @Inject constructor(
    private val repository: ReminderRepository,
    private val scheduler: ReminderScheduler,
) {
    suspend operator fun invoke(id: Int) {
        scheduler.cancel(id)
        repository.delete(id)
    }
}

/**
 * Schedules again every reminder that was not shown yet. The phone forgets
 * them when it restarts or the app is updated, and a restore from Drive brings
 * reminders that were never scheduled on this phone. A reminder whose time
 * passed meanwhile fires right away, once.
 */
class RescheduleRemindersUseCase @Inject constructor(
    private val repository: ReminderRepository,
    private val scheduler: ReminderScheduler,
) {
    suspend operator fun invoke() {
        repository.notNotified().forEach { scheduler.schedule(it.id, it.remindAt) }
    }
}

/**
 * The phone says a reminder's time arrived. [invoke] returns the reminder to
 * show, or `null` if it is not wanted (deleted, already shown, or moved to a
 * later time since it was scheduled).
 */
class TakeDueReminderUseCase @Inject constructor(private val repository: ReminderRepository) {
    suspend operator fun invoke(reminderId: Int, now: Long = System.currentTimeMillis()): Reminder? {
        val reminder = repository.get(reminderId) ?: return null
        return reminder.takeIf { !it.isNotified && it.remindAt <= now + EARLY_TOLERANCE_MS }
    }

    /** The notification was shown; the reminder stays in the list as passed. */
    suspend fun markShown(reminderId: Int) = repository.markNotified(reminderId)

    private companion object {
        /** The phone may fire an alarm slightly before its time. */
        const val EARLY_TOLERANCE_MS = 60_000L
    }
}
