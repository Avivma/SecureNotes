package com.example.securenotes.features.backup.data.remote

import com.example.securenotes.backup.service.BackupFile
import com.example.securenotes.backup.service.BatchResult
import com.example.securenotes.backup.service.DriveBackupService
import com.example.securenotes.core.utils.L
import com.example.securenotes.features.backup.data.dto.BackupNoteCodec
import com.example.securenotes.features.backup.domain.model.BackupDestination
import com.example.securenotes.features.backup.domain.model.BackupNote
import com.example.securenotes.features.backup.domain.model.RemoteBatch
import com.example.securenotes.features.backup.domain.model.RemoteNotes
import com.example.securenotes.features.backup.domain.repository.RemoteBackupStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/** Turns notes into backup files and hands them to the :backup module's [DriveBackupService]. */
class DriveRemoteBackupStore @Inject constructor(
    private val service: DriveBackupService,
) : RemoteBackupStore {

    override fun observeDestination(): Flow<BackupDestination> =
        service.status.map { BackupDestination(it.folderName, it.lastBackupAt) }

    override suspend fun setFolderName(name: String) = translatingFailures { service.setFolderName(name) }

    override suspend fun prepare(): Boolean = translatingFailures { service.prepareFolder() }

    override suspend fun upload(notes: List<BackupNote>, onProgress: (Int, Int) -> Unit): RemoteBatch =
        translatingFailures {
            val files = notes.map { BackupFile(id = it.uuid, name = fileNameFor(it.title), data = BackupNoteCodec.encode(it)) }
            service.upload(files, onProgress).toRemoteBatch()
        }

    override suspend fun delete(uuids: Collection<String>): RemoteBatch =
        translatingFailures { service.delete(uuids).toRemoteBatch() }

    override suspend fun hasBackup(): Boolean = translatingFailures { service.backupExists() }

    override suspend fun download(onProgress: (Int, Int) -> Unit): RemoteNotes = translatingFailures {
        val downloaded = service.downloadAll(onProgress)
        val notes = downloaded.files.mapNotNull { file ->
            runCatching { BackupNoteCodec.decode(file.data) }
                .onFailure { L.e("$TAG - unreadable backup file ${file.name}", it) }
                .getOrNull()
        }
        RemoteNotes(notes, unreadable = downloaded.failedCount + (downloaded.files.size - notes.size))
    }

    override fun markBackupFinished() = service.markBackupFinished()

    private fun BatchResult.toRemoteBatch() = RemoteBatch(succeededIds, failedIds, stoppedBy?.toDriveFailure())

    /** The title as a file name people can recognise in Drive. Files are matched by uuid, not by name. */
    private fun fileNameFor(title: String): String =
        title.replace(UNSAFE_FILE_CHARS, " ").trim().take(MAX_FILE_NAME_LENGTH).ifEmpty { UNTITLED }

    private companion object {
        val UNSAFE_FILE_CHARS = Regex("""[\\/:*?"<>|\p{Cntrl}]+""")
        const val MAX_FILE_NAME_LENGTH = 80
        const val UNTITLED = "Untitled"
        const val TAG = "DriveRemoteBackupStore"
    }
}
