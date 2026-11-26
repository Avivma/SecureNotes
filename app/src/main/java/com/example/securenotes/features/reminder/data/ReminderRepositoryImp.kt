package com.example.securenotes.features.reminder.data

import com.example.securenotes.features.reminder.domain.Reminder
import com.example.securenotes.features.reminder.domain.ReminderRepository
import com.example.securenotes.shared.data.db.ReminderDao
import com.example.securenotes.shared.data.db.ReminderEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class ReminderRepositoryImp @Inject constructor(
    private val dao: ReminderDao,
) : ReminderRepository {

    override fun observeReminders(): Flow<List<Reminder>> =
        dao.observeAll().map { reminders -> reminders.map { it.toDomain() } }

    override suspend fun get(id: Int): Reminder? = dao.get(id)?.toDomain()

    override suspend fun notNotified(): List<Reminder> = dao.getNotNotified().map { it.toDomain() }

    override suspend fun add(text: String, remindAt: Long): Int =
        dao.insert(ReminderEntity(text = text, remindAt = remindAt)).toInt()

    override suspend fun update(id: Int, text: String, remindAt: Long): Boolean =
        dao.update(id, text, remindAt, lastModified = System.currentTimeMillis()) > 0

    override suspend fun markNotified(id: Int) = dao.markNotified(id)

    override suspend fun delete(id: Int) {
        dao.delete(id)
    }

    private fun ReminderEntity.toDomain() = Reminder(id, text, remindAt, isNotified)
}
