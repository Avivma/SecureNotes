package com.example.securenotes.features.reminder

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.securenotes.features.backup.data.local.RoomLocalBackupStore
import com.example.securenotes.features.backup.domain.model.BackupReminder
import com.example.securenotes.features.backup.domain.model.RestorePlan
import com.example.securenotes.features.reminder.data.ReminderRepositoryImp
import com.example.securenotes.shared.data.db.NoteDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Uses an in-memory database, never the app's data. */
@RunWith(AndroidJUnit4::class)
class ReminderDatabaseTest {

    private lateinit var db: NoteDatabase
    private lateinit var reminders: ReminderRepositoryImp
    private lateinit var backup: RoomLocalBackupStore

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, NoteDatabase::class.java).build()
        reminders = ReminderRepositoryImp(db.reminderDao())
        backup = RoomLocalBackupStore(db.backupDao(), com.example.securenotes.features.recordings.data.RecordingFiles(context))
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun reminders_areListedEarliestFirst() = runBlocking {
        reminders.add("later", 9_000)
        reminders.add("sooner", 2_000)

        assertEquals(listOf("sooner", "later"), reminders.observeReminders().first().map { it.text })
    }

    @Test
    fun shownReminder_staysShown_untilItsTimeIsChanged() = runBlocking {
        val id = reminders.add("call", 2_000)
        reminders.markNotified(id)

        reminders.update(id, "call mum", 2_000)
        assertTrue("only the text changed", reminders.get(id)!!.isNotified)
        assertTrue(reminders.notNotified().isEmpty())

        reminders.update(id, "call mum", 9_000)
        assertFalse("a new time makes it due again", reminders.get(id)!!.isNotified)
        assertEquals(listOf(id), reminders.notNotified().map { it.id })
    }

    @Test
    fun newAndChangedReminders_waitForBackup_andShowingOneDoesNot() = runBlocking {
        val id = reminders.add("call", 2_000)
        assertEquals(1, backup.observePendingChangesCount().first())

        backup.markBackedUp(backup.remindersNeedingBackup().map { it.uuid })
        assertEquals(0, backup.observePendingChangesCount().first())

        reminders.markNotified(id)
        assertEquals("showing it is not a change", 0, backup.observePendingChangesCount().first())

        reminders.update(id, "call mum", 2_000)
        assertEquals(listOf("call mum"), backup.remindersNeedingBackup().map { it.text })
    }

    @Test
    fun deletedReminder_leavesATombstone_forTheNextBackup() = runBlocking {
        val id = reminders.add("call", 2_000)
        val uuid = backup.allReminders().single().uuid

        reminders.delete(id)

        assertNull(reminders.get(id))
        assertEquals(setOf(uuid), backup.deletedNoteUuids())
    }

    @Test
    fun newDriveFolder_marksRemindersForUploadAgain() = runBlocking {
        reminders.add("call", 2_000)
        backup.markBackedUp(backup.allReminders().map { it.uuid })

        backup.markAllNeedingBackup()

        assertEquals(1, backup.remindersNeedingBackup().size)
    }

    @Test
    fun restore_addsAndUpdatesReminders_andOnlyFutureOnesAreStillDue() = runBlocking {
        val future = System.currentTimeMillis() + 3_600_000
        val existingId = reminders.add("old text", 2_000)
        val existing = backup.allReminders().single()

        backup.applyRestore(
            RestorePlan(
                toInsert = emptyList(),
                toUpdate = emptyList(),
                keptLocal = 0,
                remindersToInsert = listOf(
                    BackupReminder("future", "future", future, createdAt = 1, lastModified = 1),
                    BackupReminder("passed", "passed", 1_000, createdAt = 1, lastModified = 1),
                ),
                remindersToUpdate = listOf(existing.copy(text = "new text", remindAt = future, lastModified = 99)),
            )
        )

        val all = reminders.observeReminders().first().associateBy { it.text }
        assertEquals(setOf("future", "passed", "new text"), all.keys)
        assertEquals(existingId, all.getValue("new text").id)
        assertFalse(all.getValue("future").isNotified)
        assertTrue("a passed reminder is not shown on this phone", all.getValue("passed").isNotified)
        assertEquals("what was restored counts as backed up", 0, backup.observePendingChangesCount().first())
    }
}
