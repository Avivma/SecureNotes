package com.example.securenotes.backup.service

import com.example.securenotes.backup.model.BackupException
import kotlinx.coroutines.flow.StateFlow
import java.io.InputStream
import java.io.OutputStream

/** One file to store in the backup folder. [data] is opaque to this module. */
class BackupFile(
    /** The app's stable id for the file (a note's uuid). Files are matched by it, not by name. */
    val id: String,
    /** File name without extension. Only for the user's eyes in Drive; duplicates are fine. */
    val name: String,
    val data: ByteArray,
)

/**
 * A large file (a voice recording) to store as it is, in a subfolder of the
 * backup folder. It is read as a stream and never held in memory. The content,
 * the name and the [properties] are all opaque to this module, so the app can
 * later hand over encrypted content without any change here.
 */
class BackupBlob(
    /** The app's stable id for the file. */
    val id: String,
    /** Full file name, with extension. Only for the user's eyes in Drive. */
    val name: String,
    val mimeType: String,
    /** The app's own details about the file, kept with it in Drive. Short texts only. */
    val properties: Map<String, String>,
    /** Exactly how many bytes [open] will deliver. */
    val length: Long,
    val open: () -> InputStream,
)

/** A large file found in Drive. */
class RemoteBlob internal constructor(
    val id: String,
    val properties: Map<String, String>,
    val size: Long,
    internal val driveId: String,
    internal val md5: String,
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

    /**
     * Stores each large file. One that is already in Drive (same id) is not sent
     * again and counts as succeeded: large files never change after they are made.
     */
    suspend fun uploadBlobs(blobs: List<BackupBlob>, onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }): BatchResult

    /** The large files in Drive. Empty if there are none, or no backup folder. Creates nothing. */
    suspend fun listBlobs(): List<RemoteBlob>

    /** Streams one large file into [sink] and checks it arrived complete. The caller closes [sink]. */
    suspend fun downloadBlob(blob: RemoteBlob, sink: OutputStream)

    /** Moves the files with these ids, small or large, to the Drive trash. Ids not in Drive count as succeeded. */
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
