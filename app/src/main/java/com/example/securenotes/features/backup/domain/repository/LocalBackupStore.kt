package com.example.securenotes.features.backup.domain.repository

import com.example.securenotes.features.backup.domain.model.BackupNote
import com.example.securenotes.features.backup.domain.model.BackupRecording
import com.example.securenotes.features.backup.domain.model.RemoteRecording
import com.example.securenotes.features.backup.domain.model.BackupReminder
import com.example.securenotes.features.backup.domain.model.RestorePlan
import kotlinx.coroutines.flow.Flow
import java.io.File

/** The phone side of a backup: what changed, and applying a restore. Covers notes, reminders and recordings. */
interface LocalBackupStore {
    suspend fun allNotes(): List<BackupNote>
    suspend fun notesNeedingBackup(): List<BackupNote>

    suspend fun allReminders(): List<BackupReminder>
    suspend fun remindersNeedingBackup(): List<BackupReminder>

    /** Recordings not uploaded yet, oldest first. */
    suspend fun recordingsNeedingBackup(): List<BackupRecording>

    suspend fun recordingUuids(): Set<String>

    /** A file to download a recording into. It is not a recording until [addRestoredRecording]. */
    fun newRecordingDownloadFile(): File

    /**
     * Attaches a downloaded recording to its note; it counts as backed up.
     * Returns `false` (and removes [downloaded]) if the note is not on the phone.
     */
    suspend fun addRestoredRecording(recording: RemoteRecording, downloaded: File): Boolean

    /** Uuids of the notes, reminders and recordings deleted since the last backup. */
    suspend fun deletedNoteUuids(): Set<String>

    /** How many notes, reminders and recordings were changed or deleted since the last backup. */
    fun observePendingChangesCount(): Flow<Int>

    /** For a new or replaced Drive folder: everything has to be uploaded again. */
    suspend fun markAllNeedingBackup()

    /** [uuids] may be of notes, of reminders and of recordings. */
    suspend fun markBackedUp(uuids: Collection<String>)
    suspend fun clearDeleted(uuids: Collection<String>)

    /** Inserts and updates everything in the plan in one transaction; what was restored counts as backed up. */
    suspend fun applyRestore(plan: RestorePlan)
}
