package com.example.securenotes.features.backup.domain.repository

import com.example.securenotes.features.backup.domain.model.BackupDestination
import com.example.securenotes.features.backup.domain.model.BackupNote
import com.example.securenotes.features.backup.domain.model.RemoteBatch
import com.example.securenotes.features.backup.domain.model.RemoteNotes
import kotlinx.coroutines.flow.Flow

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

    suspend fun upload(notes: List<BackupNote>, onProgress: (done: Int, total: Int) -> Unit): RemoteBatch

    suspend fun delete(uuids: Collection<String>): RemoteBatch

    /** True if the Drive folder already holds a backup. */
    suspend fun hasBackup(): Boolean

    /** Reads every note in the backup folder. Throws `NO_BACKUP_FOUND` if there is no folder. */
    suspend fun download(onProgress: (done: Int, total: Int) -> Unit): RemoteNotes

    /** Records that a complete backup finished now. */
    fun markBackupFinished()
}
