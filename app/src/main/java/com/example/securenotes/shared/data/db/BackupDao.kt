package com.example.securenotes.shared.data.db

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** A recording together with the uuid and the title of its note. */
data class RecordingWithNote(
    @Embedded val recording: RecordingEntity,
    val noteUuid: String,
    val noteTitle: String,
)

/** What the Drive backup reads and writes locally. */
@Dao
interface BackupDao {

    @Query("SELECT * FROM notes")
    suspend fun getAllNotes(): List<NoteEntity>

    @Query("SELECT * FROM notes WHERE needsBackup = 1")
    suspend fun getNotesNeedingBackup(): List<NoteEntity>

    @Query("SELECT * FROM deleted_notes")
    suspend fun getDeletedNotes(): List<DeletedNoteEntity>

    @Query("SELECT * FROM reminders")
    suspend fun getAllReminders(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE needsBackup = 1")
    suspend fun getRemindersNeedingBackup(): List<ReminderEntity>

    @Query("SELECT uuid FROM recordings")
    suspend fun getRecordingUuids(): List<String>

    /** Recordings not uploaded yet, each with the note it belongs to. One whose note is gone is left out. */
    @Query(
        "SELECT r.*, n.uuid AS noteUuid, n.title AS noteTitle FROM recordings r " +
            "INNER JOIN notes n ON n.id = r.noteId WHERE r.needsBackup = 1 ORDER BY r.createdAt ASC, r.id ASC"
    )
    suspend fun getRecordingsNeedingBackup(): List<RecordingWithNote>

    /** Notes, reminders and recordings changed, plus those deleted, since the last backup. */
    @Query(
        "SELECT (SELECT COUNT(*) FROM notes WHERE needsBackup = 1) + " +
            "(SELECT COUNT(*) FROM reminders WHERE needsBackup = 1) + " +
            "(SELECT COUNT(*) FROM recordings r INNER JOIN notes n ON n.id = r.noteId WHERE r.needsBackup = 1) + " +
            "(SELECT COUNT(*) FROM deleted_notes)"
    )
    fun observePendingChangesCount(): Flow<Int>

    @Query("UPDATE notes SET needsBackup = 1")
    suspend fun markAllNotesNeedingBackup()

    @Query("UPDATE reminders SET needsBackup = 1")
    suspend fun markAllRemindersNeedingBackup()

    @Query("UPDATE recordings SET needsBackup = 1")
    suspend fun markAllRecordingsNeedingBackup()

    @Transaction
    suspend fun markAllNeedingBackup() {
        markAllNotesNeedingBackup()
        markAllRemindersNeedingBackup()
        markAllRecordingsNeedingBackup()
    }

    @Query("UPDATE recordings SET needsBackup = 0 WHERE uuid IN (:uuids)")
    suspend fun markRecordingsBackedUp(uuids: List<String>)

    @Insert
    suspend fun insertRecording(recording: RecordingEntity)

    @Query("UPDATE reminders SET needsBackup = 0 WHERE uuid IN (:uuids)")
    suspend fun markRemindersBackedUp(uuids: List<String>)

    @Insert
    suspend fun insertReminders(reminders: List<ReminderEntity>)

    @Update
    suspend fun updateReminders(reminders: List<ReminderEntity>)

    @Query("UPDATE notes SET needsBackup = 0 WHERE uuid IN (:uuids)")
    suspend fun markBackedUp(uuids: List<String>)

    @Query("DELETE FROM deleted_notes WHERE uuid IN (:uuids)")
    suspend fun clearDeletedNotes(uuids: List<String>)

    @Insert
    suspend fun insertNotes(notes: List<NoteEntity>)

    @Update
    suspend fun updateNotes(notes: List<NoteEntity>)

    /** Applies a restore in one transaction, so a failure leaves the notes as they were. */
    @Transaction
    suspend fun applyRestore(
        inserts: List<NoteEntity>,
        updates: List<NoteEntity>,
        reminderInserts: List<ReminderEntity> = emptyList(),
        reminderUpdates: List<ReminderEntity> = emptyList(),
    ) {
        insertNotes(inserts)
        updateNotes(updates)
        insertReminders(reminderInserts)
        updateReminders(reminderUpdates)
    }
}
