package com.example.securenotes.features.backup.domain.usecase

import com.example.securenotes.features.backup.domain.model.BackupDestination
import com.example.securenotes.features.backup.domain.model.BackupResult
import com.example.securenotes.features.backup.domain.repository.LocalBackupStore
import com.example.securenotes.features.backup.domain.repository.RemoteBackupStore
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/**
 * "Back up now": uploads the notes changed since the last backup and removes
 * from Drive the notes deleted since then.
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

        val uploads = remote.upload(local.notesNeedingBackup(), onProgress)
        local.markBackedUp(uploads.succeeded)
        if (uploads.stoppedBy != null) {
            return BackupResult(uploads.succeeded.size, deleted = 0, uploads.failed.size, uploads.stoppedBy)
        }

        val deletes = remote.delete(local.deletedNoteUuids())
        local.clearDeleted(deletes.succeeded)

        val result = BackupResult(
            uploaded = uploads.succeeded.size,
            deleted = deletes.succeeded.size,
            failed = uploads.failed.size + deletes.failed.size,
            stoppedBy = deletes.stoppedBy,
        )
        if (result.isComplete) remote.markBackupFinished()
        return result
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
