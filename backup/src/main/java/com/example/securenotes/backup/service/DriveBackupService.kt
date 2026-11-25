package com.example.securenotes.backup.service

import com.example.securenotes.backup.model.BackupException
import kotlinx.coroutines.flow.StateFlow

/** One file to store in the backup folder. [data] is opaque to this module. */
class BackupFile(
    /** The app's stable id for the file (a note's uuid). Files are matched by it, not by name. */
    val id: String,
    /** File name without extension. Only for the user's eyes in Drive; duplicates are fine. */
    val name: String,
    val data: ByteArray,
)

/** Where the backup lives and when it last ran. */
data class BackupStatus(
    val folderName: String,
    /** Epoch millis of the last successful backup, or `null` if there was none. */
    val lastBackupAt: Long?,
)

/**
 * Result of a batch. A single bad file does not stop the batch ([failedIds]);
 * a problem that would fail every file does ([stoppedBy]), and whatever
 * succeeded before it is still reported in [succeededIds].
 */
class BatchResult(
    val succeededIds: Set<String>,
    val failedIds: Set<String>,
    val stoppedBy: BackupException?,
)

/** [failedCount] files could not be downloaded; the rest are in [files]. */
class DownloadResult(
    val files: List<BackupFile>,
    val failedCount: Int,
)

/**
 * Stores files in one folder of the connected account's Google Drive.
 * Failures throw [BackupException] unless stated otherwise.
 */
interface DriveBackupService {

    val status: StateFlow<BackupStatus>

    /** Renames the backup folder (also in Drive, if it was already created). */
    suspend fun setFolderName(name: String)

    /**
     * Makes sure the folder exists in Drive. Returns `true` if it had to be found
     * or created anew (first backup, new account, folder deleted in Drive): the
     * caller should then upload everything, not only what changed.
     */
    suspend fun prepareFolder(): Boolean

    /** Creates or replaces each file. [onProgress] gets (done, total) after every file. */
    suspend fun upload(files: List<BackupFile>, onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }): BatchResult

    /** Moves the files with these ids to the Drive trash. Ids not in Drive count as succeeded. */
    suspend fun delete(ids: Collection<String>): BatchResult

    /**
     * Downloads every file of the backup folder, for a restore. Throws
     * [BackupException.Reason.NO_BACKUP] if the folder does not exist in Drive.
     */
    suspend fun downloadAll(onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }): DownloadResult

    /**
     * True if the backup folder exists in Drive and holds at least one file. Creates
     * nothing. Finds the folder whatever it is named and updates [status] with its name.
     */
    suspend fun backupExists(): Boolean

    /** Re-reads [status] from storage, e.g. after the account was disconnected. */
    fun refreshStatus()

    /** Records that a backup finished now; shown as [BackupStatus.lastBackupAt]. */
    fun markBackupFinished()
}
