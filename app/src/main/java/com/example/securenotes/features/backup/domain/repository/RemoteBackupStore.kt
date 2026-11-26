package com.example.securenotes.features.backup.domain.repository

import com.example.securenotes.features.backup.domain.model.BackupDestination
import com.example.securenotes.features.backup.domain.model.BackupNote
import com.example.securenotes.features.backup.domain.model.BackupRecording
import com.example.securenotes.features.backup.domain.model.RemoteRecording
import com.example.securenotes.features.backup.domain.model.BackupReminder
import com.example.securenotes.features.backup.domain.model.RemoteBatch
import com.example.securenotes.features.backup.domain.model.RemoteNotes
import kotlinx.coroutines.flow.Flow
import java.io.File

/**
 * The Drive side of a backup. Problems that stop a whole operation throw
 * `DriveFailureException`; problems with single notes are reported in [RemoteBatch].
 */
interface RemoteBackupStore {
    fun observeDestination(): Flow<BackupDestination>

    suspend fun setFolderName(name: String)

    /**
     * Makes sure the backup folder exists. Returns `true` if the folder is new to
     * this install, so every note has to be uploaded, not only the changed ones.
     */
    suspend fun prepare(): Boolean

    /** Uploads the notes and the reminders, each as its own file. */
    suspend fun upload(
        notes: List<BackupNote>,
        reminders: List<BackupReminder>,
        onProgress: (done: Int, total: Int) -> Unit,
    ): RemoteBatch

    /**
     * Uploads the recordings, each as its own sound file. One that is already in
     * Drive is not sent again.
     */
    suspend fun uploadRecordings(
        recordings: List<BackupRecording>,
        onProgress: (done: Int, total: Int) -> Unit,
    ): RemoteBatch

    /** The recordings in the backup. Empty if there are none. */
    suspend fun listRecordings(): List<RemoteRecording>

    /** Downloads one recording into [into] and checks it arrived complete. Throws `DriveFailureException`. */
    suspend fun downloadRecording(recording: RemoteRecording, into: File)

    /** [uuids] may be of notes, of reminders and of recordings. */
    suspend fun delete(uuids: Collection<String>): RemoteBatch

    /** True if the Drive folder already holds a backup. */
    suspend fun hasBackup(): Boolean

    /** Reads every note and reminder in the backup folder. Throws `NO_BACKUP_FOUND` if there is no folder. */
    suspend fun download(onProgress: (done: Int, total: Int) -> Unit): RemoteNotes

    /** Records that a complete backup finished now. */
    fun markBackupFinished()
}
