package com.example.securenotes.features.backup.domain.repository

import com.example.securenotes.features.backup.domain.model.BackupNote
import kotlinx.coroutines.flow.Flow

/** The phone side of a backup: what changed, and applying a restore. */
interface LocalBackupStore {
    suspend fun allNotes(): List<BackupNote>
    suspend fun notesNeedingBackup(): List<BackupNote>
    suspend fun deletedNoteUuids(): Set<String>
    /** How many notes were changed or deleted since the last backup. */
    fun observePendingChangesCount(): Flow<Int>

    /** For a new or replaced Drive folder: everything has to be uploaded again. */
    suspend fun markAllNeedingBackup()
    suspend fun markBackedUp(uuids: Collection<String>)
    suspend fun clearDeleted(uuids: Collection<String>)

    /** Inserts and updates the notes in one transaction; restored notes count as backed up. */
    suspend fun applyRestore(toInsert: List<BackupNote>, toUpdate: List<BackupNote>)
}
