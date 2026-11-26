package com.example.securenotes.features.backup.domain.usecase

import com.example.securenotes.features.backup.domain.model.BackupDestination
import com.example.securenotes.features.backup.domain.model.BackupResult
import com.example.securenotes.features.backup.domain.repository.ConnectionInfo
import com.example.securenotes.features.backup.domain.repository.LocalBackupStore
import com.example.securenotes.features.backup.domain.repository.RemoteBackupStore
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/**
 * "Back up now": uploads the notes and reminders changed since the last backup
 * and removes from Drive those deleted since then.
 *
 * A note is only marked as backed up once Drive confirmed it, so a backup that
 * fails half way loses nothing: the next one continues with what is left.
 */
class BackupNotesUseCase @Inject constructor(
    private val local: LocalBackupStore,
    private val remote: RemoteBackupStore,
) {
    suspend operator fun invoke(onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }): BackupResult {
        if (remote.prepare()) local.markAllNeedingBackup()

        val notes = local.notesNeedingBackup()
        val reminders = local.remindersNeedingBackup()
        val recordings = local.recordingsNeedingBackup()
        val small = notes.size + reminders.size
        val total = small + recordings.size

        val uploads = remote.upload(notes, reminders) { done, _ -> onProgress(done, total) }
        local.markBackedUp(uploads.succeeded)
        if (uploads.stoppedBy != null) {
            return BackupResult(uploads.succeeded.size, deleted = 0, uploads.failed.size, uploads.stoppedBy)
        }

        // After the notes, so the note a recording belongs to is already in Drive.
        val recordingUploads = remote.uploadRecordings(recordings) { done, _ -> onProgress(small + done, total) }
        local.markBackedUp(recordingUploads.succeeded)
        val uploaded = uploads.succeeded.size + recordingUploads.succeeded.size
        val failedUploads = uploads.failed.size + recordingUploads.failed.size
        if (recordingUploads.stoppedBy != null) {
            return BackupResult(uploaded, deleted = 0, failedUploads, recordingUploads.stoppedBy)
        }

        val deletes = remote.delete(local.deletedNoteUuids())
        local.clearDeleted(deletes.succeeded)

        val result = BackupResult(
            uploaded = uploaded,
            deleted = deletes.succeeded.size,
            failed = failedUploads + deletes.failed.size,
            stoppedBy = deletes.stoppedBy,
        )
        if (result.isComplete) remote.markBackupFinished()
        return result
    }
}

/**
 * Recordings are large. When the phone is on a connection that may cost money
 * (mobile data) and a lot is waiting to be uploaded, the user is asked first.
 * Returns how many bytes of recordings are waiting if asking is called for, else `null`.
 */
class RecordingsWaitingOnMobileDataUseCase @Inject constructor(
    private val local: LocalBackupStore,
    private val connection: ConnectionInfo,
) {
    suspend operator fun invoke(): Long? {
        if (!connection.isMetered()) return null
        val waiting = local.recordingsNeedingBackup().sumOf { it.file.length() }
        return waiting.takeIf { it > ASK_ABOVE_BYTES }
    }

    private companion object {
        const val ASK_ABOVE_BYTES = 10L * 1024 * 1024
    }
}

class ObserveBackupDestinationUseCase @Inject constructor(private val remote: RemoteBackupStore) {
    operator fun invoke(): Flow<BackupDestination> = remote.observeDestination()
}

class ObservePendingBackupChangesUseCase @Inject constructor(private val local: LocalBackupStore) {
    operator fun invoke(): Flow<Int> = local.observePendingChangesCount()
}

class RenameBackupFolderUseCase @Inject constructor(private val remote: RemoteBackupStore) {
    suspend operator fun invoke(name: String) = remote.setFolderName(name)
}
