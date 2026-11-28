package com.example.securenotes.features.backup.data.remote

import com.example.securenotes.backup.service.BackupBlob
import com.example.securenotes.backup.service.BackupFile
import com.example.securenotes.backup.service.BatchResult
import com.example.securenotes.backup.service.DriveBackupService
import com.example.securenotes.backup.service.RemoteBlob
import com.example.securenotes.core.utils.L
import com.example.securenotes.features.backup.data.dto.BackupNoteCodec
import com.example.securenotes.features.backup.data.dto.BackupReminderCodec
import com.example.securenotes.features.backup.domain.model.BackupDestination
import com.example.securenotes.features.backup.domain.model.BackupNote
import com.example.securenotes.features.backup.domain.model.BackupRecording
import com.example.securenotes.features.backup.domain.model.NO_NOTE_UUID
import com.example.securenotes.features.backup.domain.model.BackupReminder
import com.example.securenotes.features.backup.domain.model.DriveFailure
import com.example.securenotes.features.backup.domain.model.DriveFailureException
import com.example.securenotes.features.backup.domain.model.RemoteBatch
import com.example.securenotes.features.backup.domain.model.RemoteNotes
import com.example.securenotes.features.backup.domain.model.RemoteRecording
import com.example.securenotes.features.backup.domain.repository.RemoteBackupStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

/**
 * Turns notes, reminders and recordings into backup files and hands them to the
 * :backup module's [DriveBackupService].
 *
 * This class is the one place where content is prepared for Drive and read back
 * from it. The :backup module only moves opaque bytes, so encrypting the backup
 * later means changing what is handed over here (content, file names and the
 * details kept with a recording), and nothing below.
 */
class DriveRemoteBackupStore @Inject constructor(
    private val service: DriveBackupService,
) : RemoteBackupStore {

    /** The recordings last listed, so a download does not have to look each one up again. */
    @Volatile
    private var listedRecordings: Map<String, RemoteBlob> = emptyMap()

    override fun observeDestination(): Flow<BackupDestination> =
        service.status.map { BackupDestination(it.folderName, it.lastBackupAt) }

    override suspend fun setFolderName(name: String) = translatingFailures { service.setFolderName(name) }

    override suspend fun prepare(): Boolean = translatingFailures { service.prepareFolder() }

    override suspend fun upload(
        notes: List<BackupNote>,
        reminders: List<BackupReminder>,
        onProgress: (Int, Int) -> Unit,
    ): RemoteBatch = translatingFailures {
        val noteFiles = notes.map {
            BackupFile(id = it.uuid, name = fileNameFor(it.title), data = BackupNoteCodec.encode(it))
        }
        val reminderFiles = reminders.map {
            BackupFile(
                id = it.uuid,
                name = REMINDER_FILE_PREFIX + fileNameFor(it.text),
                data = BackupReminderCodec.encode(it),
            )
        }
        service.upload(noteFiles + reminderFiles, onProgress).toRemoteBatch()
    }

    override suspend fun uploadRecordings(
        recordings: List<BackupRecording>,
        onProgress: (Int, Int) -> Unit,
    ): RemoteBatch = translatingFailures {
        val blobs = recordings.map { recording ->
            BackupBlob(
                id = recording.uuid,
                name = recordingFileName(recording),
                mimeType = RECORDING_MIME,
                properties = mapOf(
                    PROPERTY_NOTE to recording.noteUuid,
                    PROPERTY_DURATION to recording.durationMs.toString(),
                    PROPERTY_CREATED to recording.createdAt.toString(),
                ),
                length = recording.file.length(),
                open = { recording.file.inputStream() },
            )
        }
        service.uploadBlobs(blobs, onProgress).toRemoteBatch()
    }

    override suspend fun listRecordings(): List<RemoteRecording> = translatingFailures {
        val blobs = service.listBlobs()
        listedRecordings = blobs.associateBy { it.id }
        blobs.mapNotNull { blob ->
            val noteUuid = blob.properties[PROPERTY_NOTE]
            if (noteUuid.isNullOrEmpty()) {
                L.e("$TAG - recording ${blob.id} in Drive does not say which note it belongs to")
                return@mapNotNull null
            }
            RemoteRecording(
                uuid = blob.id,
                noteUuid = noteUuid,
                durationMs = blob.properties[PROPERTY_DURATION]?.toLongOrNull() ?: 0L,
                createdAt = blob.properties[PROPERTY_CREATED]?.toLongOrNull() ?: System.currentTimeMillis(),
                sizeBytes = blob.size,
            )
        }
    }

    override suspend fun downloadRecording(recording: RemoteRecording, into: File) = translatingFailures {
        val blob = listedRecordings[recording.uuid]
            ?: service.listBlobs().firstOrNull { it.id == recording.uuid }
            ?: throw DriveFailureException(DriveFailure.UNKNOWN)
        try {
            into.outputStream().use { service.downloadBlob(blob, it) }
        } catch (e: IOException) {
            // The phone's own storage failed (for example, it is full).
            throw DriveFailureException(DriveFailure.UNKNOWN, e)
        }
    }

    override suspend fun delete(uuids: Collection<String>): RemoteBatch =
        translatingFailures { service.delete(uuids).toRemoteBatch() }

    override suspend fun hasBackup(): Boolean = translatingFailures { service.backupExists() }

    override suspend fun download(onProgress: (Int, Int) -> Unit): RemoteNotes = translatingFailures {
        val downloaded = service.downloadAll(onProgress)
        val (reminderFiles, noteFiles) = downloaded.files.partition { BackupReminderCodec.isReminder(it.data) }
        val notes = noteFiles.mapNotNull { file ->
            runCatching { BackupNoteCodec.decode(file.data) }
                .onFailure { L.e("$TAG - unreadable backup file ${file.name}", it) }
                .getOrNull()
        }
        val reminders = reminderFiles.mapNotNull { file ->
            runCatching { BackupReminderCodec.decode(file.data) }
                .onFailure { L.e("$TAG - unreadable reminder file ${file.name}", it) }
                .getOrNull()
        }
        val read = notes.size + reminders.size
        RemoteNotes(notes, unreadable = downloaded.failedCount + (downloaded.files.size - read), reminders = reminders)
    }

    override fun markBackupFinished() = service.markBackupFinished()

    private fun BatchResult.toRemoteBatch() = RemoteBatch(succeededIds, failedIds, stoppedBy?.toDriveFailure())

    /** The title as a file name people can recognise in Drive. Files are matched by uuid, not by name. */
    private fun fileNameFor(title: String): String =
        title.replace(UNSAFE_FILE_CHARS, " ").trim().take(MAX_FILE_NAME_LENGTH).ifEmpty { UNTITLED }

    /** For example "Shopping list - 2026-11-26 08.41.m4a". */
    private fun recordingFileName(recording: BackupRecording): String {
        val time = SimpleDateFormat(RECORDING_TIME_PATTERN, Locale.US).format(Date(recording.createdAt))
        val owner = if (recording.noteUuid == NO_NOTE_UUID) NO_NOTE_FILE_NAME else fileNameFor(recording.noteTitle)
        return "$owner - $time$RECORDING_EXTENSION"
    }

    private companion object {
        const val RECORDING_MIME = "audio/mp4"
        const val RECORDING_EXTENSION = ".m4a"
        const val RECORDING_TIME_PATTERN = "yyyy-MM-dd HH.mm"

        /** Details kept with each recording in Drive. */
        const val PROPERTY_NOTE = "noteUuid"
        const val PROPERTY_DURATION = "durationMs"
        const val PROPERTY_CREATED = "createdAt"

        val UNSAFE_FILE_CHARS = Regex("""[\\/:*?"<>|\p{Cntrl}]+""")
        const val MAX_FILE_NAME_LENGTH = 80
        const val UNTITLED = "Untitled"
        const val NO_NOTE_FILE_NAME = "No note"
        const val REMINDER_FILE_PREFIX = "Reminder - "
        const val TAG = "DriveRemoteBackupStore"
    }
}
