package com.example.securenotes.features.backup

import com.example.securenotes.features.backup.data.dto.BackupNoteCodec
import com.example.securenotes.features.backup.data.dto.BackupReminderCodec
import com.example.securenotes.features.backup.domain.model.BackupNote
import com.example.securenotes.features.backup.domain.model.BackupReminder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupReminderCodecTest {

    private val reminder = BackupReminder(
        uuid = "r1",
        text = "Call the dentist \"today\"",
        remindAt = 1_795_000_000_000L,
        createdAt = 3,
        lastModified = 5,
    )

    @Test
    fun reminder_survivesTheBackupFile() {
        assertEquals(reminder, BackupReminderCodec.decode(BackupReminderCodec.encode(reminder)))
    }

    @Test
    fun reminderFile_isToldApartFromANoteFile() {
        val note = BackupNote("n1", "t", "hello", "hello", 5, 3, false, 0, 0)

        assertTrue(BackupReminderCodec.isReminder(BackupReminderCodec.encode(reminder)))
        assertFalse(BackupReminderCodec.isReminder(BackupNoteCodec.encode(note)))
    }

    @Test
    fun fileThatIsNotJson_isNotAReminder() {
        assertFalse(BackupReminderCodec.isReminder("not json".toByteArray()))
    }
}
