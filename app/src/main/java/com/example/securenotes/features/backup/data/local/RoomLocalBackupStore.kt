package com.example.securenotes.features.backup.data.local

import com.example.securenotes.core.utils.L
import com.example.securenotes.features.backup.domain.model.BackupNote
import com.example.securenotes.features.backup.domain.model.BackupRecording
import com.example.securenotes.features.backup.domain.model.NO_NOTE_UUID
import com.example.securenotes.features.recordings.domain.Recording
import com.example.securenotes.features.backup.domain.model.RemoteRecording
import com.example.securenotes.features.backup.domain.model.BackupReminder
import com.example.securenotes.features.backup.domain.model.RestorePlan
import com.example.securenotes.features.backup.domain.repository.LocalBackupStore
import com.example.securenotes.shared.data.db.BackupDao
import com.example.securenotes.features.recordings.data.RecordingFiles
import com.example.securenotes.shared.data.db.NoteEntity
import com.example.securenotes.shared.data.db.RecordingEntity
import com.example.securenotes.shared.data.db.ReminderEntity
import kotlinx.coroutines.flow.Flow
import java.io.File
import javax.inject.Inject

class RoomLocalBackupStore @Inject constructor(
    private val dao: BackupDao,
    private val recordingFiles: RecordingFiles,
) : LocalBackupStore {

    override suspend fun allNotes(): List<BackupNote> = dao.getAllNotes().map { it.toBackupNote() }

    override suspend fun notesNeedingBackup(): List<BackupNote> =
        dao.getNotesNeedingBackup().map { it.toBackupNote() }

    override suspend fun allReminders(): List<BackupReminder> = dao.getAllReminders().map { it.toBackupReminder() }

    override suspend fun remindersNeedingBackup(): List<BackupReminder> =
        dao.getRemindersNeedingBackup().map { it.toBackupReminder() }

    /** A recording whose sound file is missing cannot be uploaded; it is left out. */
    override suspend fun recordingsNeedingBackup(): List<BackupRecording> =
        dao.getRecordingsNeedingBackup().mapNotNull { row ->
            val file = recordingFiles.fileNamed(row.recording.fileName)
            if (!file.isFile) {
                L.e("$TAG - recording ${row.recording.id} has no sound file")
                return@mapNotNull null
            }
            BackupRecording(
                uuid = row.recording.uuid,
                noteUuid = row.noteUuid,
                noteTitle = row.noteTitle,
                durationMs = row.recording.durationMs,
                createdAt = row.recording.createdAt,
                file = file,
            )
        }

    override suspend fun recordingUuids(): Set<String> = dao.getRecordingUuids().toSet()

    override fun newRecordingDownloadFile(): File {
        val target = recordingFiles.newFile()
        return File(target.parentFile, target.name + DOWNLOAD_SUFFIX)
    }

    override suspend fun addRestoredRecording(recording: RemoteRecording, downloaded: File): Boolean {
        val noteId = if (recording.noteUuid == NO_NOTE_UUID) {
            Recording.NO_NOTE
        } else {
            dao.getAllNotes().firstOrNull { it.uuid == recording.noteUuid }?.id
        }
        val file = File(downloaded.parentFile, downloaded.name.removeSuffix(DOWNLOAD_SUFFIX))
        if (noteId == null || !downloaded.renameTo(file)) {
            downloaded.delete()
            return false
        }
        dao.insertRecording(
            RecordingEntity(
                uuid = recording.uuid,
                noteId = noteId,
                fileName = file.name,
                durationMs = recording.durationMs,
                createdAt = recording.createdAt,
                needsBackup = false,
            )
        )
        return true
    }

    override suspend fun deletedNoteUuids(): Set<String> = dao.getDeletedNotes().map { it.uuid }.toSet()

    override fun observePendingChangesCount(): Flow<Int> = dao.observePendingChangesCount()

    override suspend fun markAllNeedingBackup() = dao.markAllNeedingBackup()

    override suspend fun markBackedUp(uuids: Collection<String>) =
        uuids.chunked(SQL_BATCH).forEach {
            dao.markBackedUp(it)
            dao.markRemindersBackedUp(it)
            dao.markRecordingsBackedUp(it)
        }

    override suspend fun clearDeleted(uuids: Collection<String>) =
        uuids.chunked(SQL_BATCH).forEach { dao.clearDeletedNotes(it) }

    override suspend fun applyRestore(plan: RestorePlan) {
        val noteIds = dao.getAllNotes().associate { it.uuid to it.id }
        val reminderIds = dao.getAllReminders().associate { it.uuid to it.id }
        val now = System.currentTimeMillis()
        dao.applyRestore(
            inserts = plan.toInsert.map { it.toEntity(id = 0) },
            updates = plan.toUpdate.mapNotNull { note -> noteIds[note.uuid]?.let { note.toEntity(id = it) } },
            reminderInserts = plan.remindersToInsert.map { it.toEntity(id = 0, now) },
            reminderUpdates = plan.remindersToUpdate.mapNotNull { reminder ->
                reminderIds[reminder.uuid]?.let { reminder.toEntity(id = it, now) }
            },
        )
    }

    private fun NoteEntity.toBackupNote() = BackupNote(
        uuid = uuid,
        title = title,
        content = content,
        plainContent = plainContent,
        lastModified = lastModified,
        createdAt = createdAt,
        isFavorite = isFavorite,
        sortOrder = sortOrder,
        lastOpenedAt = lastOpenedAt,
    )

    private fun BackupNote.toEntity(id: Int) = NoteEntity(
        id = id,
        uuid = uuid,
        title = title,
        content = content,
        plainContent = plainContent,
        lastModified = lastModified,
        createdAt = createdAt,
        isFavorite = isFavorite,
        sortOrder = sortOrder,
        lastOpenedAt = lastOpenedAt,
        needsBackup = false,
    )

    private fun ReminderEntity.toBackupReminder() = BackupReminder(uuid, text, remindAt, createdAt, lastModified)

    /** A restored reminder whose time already passed is not shown as a notification on this phone. */
    private fun BackupReminder.toEntity(id: Int, now: Long) = ReminderEntity(
        id = id,
        uuid = uuid,
        text = text,
        remindAt = remindAt,
        createdAt = createdAt,
        lastModified = lastModified,
        isNotified = remindAt <= now,
        needsBackup = false,
    )

    private companion object {
        /** SQLite limits how many `?` one statement can have. */
        const val SQL_BATCH = 500

        /** A download in progress is not yet a recording. */
        const val DOWNLOAD_SUFFIX = ".part"
        const val TAG = "RoomLocalBackupStore"
    }
}
