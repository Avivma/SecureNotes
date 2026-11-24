package com.example.securenotes.shared.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** What the Drive backup reads and writes locally. */
@Dao
interface BackupDao {

    @Query("SELECT * FROM notes")
    suspend fun getAllNotes(): List<NoteEntity>

    @Query("SELECT * FROM notes WHERE needsBackup = 1")
    suspend fun getNotesNeedingBackup(): List<NoteEntity>

    @Query("SELECT * FROM deleted_notes")
    suspend fun getDeletedNotes(): List<DeletedNoteEntity>

    /** Notes changed plus notes deleted since the last backup. */
    @Query("SELECT (SELECT COUNT(*) FROM notes WHERE needsBackup = 1) + (SELECT COUNT(*) FROM deleted_notes)")
    fun observePendingChangesCount(): Flow<Int>

    @Query("UPDATE notes SET needsBackup = 1")
    suspend fun markAllNeedingBackup()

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
    suspend fun applyRestore(inserts: List<NoteEntity>, updates: List<NoteEntity>) {
        insertNotes(inserts)
        updateNotes(updates)
    }
}
