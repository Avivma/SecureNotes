package com.example.securenotes.features.reminder

import com.example.securenotes.features.reminder.domain.DeleteReminderUseCase
import com.example.securenotes.features.reminder.domain.Reminder
import com.example.securenotes.features.reminder.domain.ReminderRepository
import com.example.securenotes.features.reminder.domain.ReminderScheduler
import com.example.securenotes.features.reminder.domain.RescheduleRemindersUseCase
import com.example.securenotes.features.reminder.domain.SaveReminderUseCase
import com.example.securenotes.features.reminder.domain.SaveReminderUseCase.Result
import com.example.securenotes.features.reminder.domain.TakeDueReminderUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderUseCasesTest {

    private val repository = FakeRepository()
    private val scheduler = FakeScheduler()
    private val save = SaveReminderUseCase(repository, scheduler)

    @Test
    fun newReminder_isSavedTrimmed_andScheduled() = runBlocking {
        assertEquals(Result.SAVED, save(id = null, text = "  call mum ", remindAt = 5_000, now = 1_000))

        val saved = repository.reminders.values.single()
        assertEquals("call mum", saved.text)
        assertEquals(mapOf(saved.id to 5_000L), scheduler.scheduled)
    }

    @Test
    fun reminderWithoutText_orWithATimeThatPassed_isNotSaved() = runBlocking {
        assertEquals(Result.EMPTY_TEXT, save(null, "   ", remindAt = 5_000, now = 1_000))
        assertEquals(Result.TIME_PASSED, save(null, "call mum", remindAt = 1_000, now = 1_000))

        assertTrue(repository.reminders.isEmpty())
        assertTrue(scheduler.scheduled.isEmpty())
    }

    @Test
    fun movingAReminder_schedulesItAtTheNewTime_andMakesItDueAgain() = runBlocking {
        val id = repository.add("call mum", 2_000)
        repository.markNotified(id)

        assertEquals(Result.SAVED, save(id, "call mum", remindAt = 9_000, now = 3_000))

        assertEquals(mapOf(id to 9_000L), scheduler.scheduled)
        assertEquals(false, repository.get(id)?.isNotified)
    }

    @Test
    fun correctingTheTextOfAPassedReminder_keepsItPassed_andSchedulesNothing() = runBlocking {
        val id = repository.add("cal mum", 2_000)
        repository.markNotified(id)

        assertEquals(Result.SAVED, save(id, "call mum", remindAt = 2_000, now = 3_000))

        assertEquals("call mum", repository.get(id)?.text)
        assertEquals(true, repository.get(id)?.isNotified)
        assertTrue(scheduler.scheduled.isEmpty())
    }

    @Test
    fun savingADeletedReminder_reportsItIsGone() = runBlocking {
        assertEquals(Result.NOT_FOUND, save(id = 42, text = "x", remindAt = 9_000, now = 1_000))
    }

    @Test
    fun deletingAReminder_cancelsIt() = runBlocking {
        save(null, "call mum", 5_000, now = 1_000)
        val id = repository.reminders.keys.single()

        DeleteReminderUseCase(repository, scheduler)(id)

        assertTrue(repository.reminders.isEmpty())
        assertTrue(scheduler.scheduled.isEmpty())
    }

    @Test
    fun rescheduling_skipsRemindersThatWereAlreadyShown() = runBlocking {
        val shown = repository.add("old", 1_000)
        repository.markNotified(shown)
        val waiting = repository.add("new", 9_000)

        RescheduleRemindersUseCase(repository, scheduler)()

        assertEquals(mapOf(waiting to 9_000L), scheduler.scheduled)
    }

    @Test
    fun aDueReminder_isShownOnce() = runBlocking {
        val id = repository.add("call mum", 5_000)
        val takeDue = TakeDueReminderUseCase(repository)

        assertEquals("call mum", takeDue(id, now = 5_000)?.text)
        takeDue.markShown(id)

        assertNull(takeDue(id, now = 5_000))
        assertEquals("it stays in the list as passed", 1, repository.reminders.size)
    }

    @Test
    fun anAlarmForAMovedOrDeletedReminder_showsNothing() = runBlocking {
        val moved = repository.add("later", 10 * 60_000L)
        val takeDue = TakeDueReminderUseCase(repository)

        assertNull(takeDue(moved, now = 60_000L))
        assertNull(takeDue(99, now = 60_000L))
    }

    private class FakeRepository : ReminderRepository {
        val reminders = linkedMapOf<Int, Reminder>()
        private var nextId = 1

        override fun observeReminders(): Flow<List<Reminder>> = flowOf(reminders.values.toList())
        override suspend fun get(id: Int): Reminder? = reminders[id]
        override suspend fun notNotified(): List<Reminder> = reminders.values.filter { !it.isNotified }

        override suspend fun add(text: String, remindAt: Long): Int {
            val id = nextId++
            reminders[id] = Reminder(id, text, remindAt)
            return id
        }

        override suspend fun update(id: Int, text: String, remindAt: Long): Boolean {
            val old = reminders[id] ?: return false
            val isNotified = old.isNotified && old.remindAt == remindAt
            reminders[id] = old.copy(text = text, remindAt = remindAt, isNotified = isNotified)
            return true
        }

        override suspend fun markNotified(id: Int) {
            reminders[id]?.let { reminders[id] = it.copy(isNotified = true) }
        }

        override suspend fun delete(id: Int) {
            reminders.remove(id)
        }
    }

    private class FakeScheduler : ReminderScheduler {
        val scheduled = mutableMapOf<Int, Long>()
        override val isExactTimeAllowed = true

        override fun schedule(reminderId: Int, at: Long) {
            scheduled[reminderId] = at
        }

        override fun cancel(reminderId: Int) {
            scheduled.remove(reminderId)
        }
    }
}
