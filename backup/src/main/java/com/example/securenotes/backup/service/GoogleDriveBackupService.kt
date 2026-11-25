package com.example.securenotes.backup.service

import com.example.securenotes.backup.auth.DriveAuthManager
import com.example.securenotes.backup.drive.DriveRestClient
import com.example.securenotes.backup.model.BackupException
import com.example.securenotes.backup.model.BackupException.Reason
import com.example.securenotes.backup.store.BackupPrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

class GoogleDriveBackupService(
    private val auth: DriveAuthManager,
    private val prefs: BackupPrefs,
) : DriveBackupService {

    private val drive = DriveRestClient()

    private val _status = MutableStateFlow(readStatus())
    override val status: StateFlow<BackupStatus> = _status.asStateFlow()

    override fun refreshStatus() {
        _status.value = readStatus()
    }

    override suspend fun setFolderName(name: String) = withContext(Dispatchers.IO) {
        val newName = name.trim()
        if (newName.isEmpty() || newName == folderName()) return@withContext
        val folderId = prefs.folderId
        if (folderId != null) {
            val token = auth.accessToken()
            if (drive.folderName(token, folderId) != null) drive.rename(token, folderId, newName)
        }
        prefs.folderName = newName
        _status.value = readStatus()
    }

    override suspend fun prepareFolder(): Boolean = withContext(Dispatchers.IO) {
        val token = auth.accessToken()
        val known = prefs.folderId
        // A folder from an earlier connection is reused, so reconnecting does not create a second one.
        val folderId = existingFolderId(token)
            ?: drive.createFolder(token, folderName()).also { prefs.folderId = it }
        folderId != known
    }

    override suspend fun upload(files: List<BackupFile>, onProgress: (Int, Int) -> Unit): BatchResult =
        withContext(Dispatchers.IO) {
            if (files.isEmpty()) return@withContext BatchResult(emptySet(), emptySet(), null)
            val token = auth.accessToken()
            val folderId = folderId()
            val existing = drive.listFiles(token, folderId).filter { it.appId != null }.associateBy { it.appId }
            val byId = files.associateBy { it.id }
            var done = 0
            runBatch(byId.keys) { id ->
                val file = byId.getValue(id)
                val fileName = file.name + FILE_EXTENSION
                val driveFile = existing[id]
                if (driveFile == null) {
                    drive.createFile(token, folderId, fileName, id, file.data)
                } else {
                    drive.updateFile(token, driveFile.id, fileName, file.data)
                }
                onProgress(++done, files.size)
            }
        }

    override suspend fun delete(ids: Collection<String>): BatchResult = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext BatchResult(emptySet(), emptySet(), null)
        val token = auth.accessToken()
        val existing = drive.listFiles(token, folderId()).filter { it.appId != null }.associateBy { it.appId }
        runBatch(ids) { id -> existing[id]?.let { drive.trash(token, it.id) } }
    }

    override suspend fun downloadAll(onProgress: (Int, Int) -> Unit): DownloadResult = withContext(Dispatchers.IO) {
        val token = auth.accessToken()
        val folderId = existingFolderId(token)
            ?: throw BackupException(Reason.NO_BACKUP, "No backup folder in Drive")
        val driveFiles = drive.listFiles(token, folderId).filter { it.appId != null }
        val files = mutableListOf<BackupFile>()
        var failed = 0
        driveFiles.forEachIndexed { index, driveFile ->
            try {
                val name = driveFile.name.removeSuffix(FILE_EXTENSION)
                files += BackupFile(driveFile.appId!!, name, drive.download(token, driveFile.id))
            } catch (e: BackupException) {
                // A problem that would repeat for every file ends the restore; nothing was changed yet.
                if (e.reason != Reason.UNKNOWN) throw e
                failed++
            }
            onProgress(index + 1, driveFiles.size)
        }
        DownloadResult(files, failed)
    }

    override suspend fun backupExists(): Boolean = withContext(Dispatchers.IO) {
        val token = auth.accessToken()
        val folderId = existingFolderId(token) ?: return@withContext false
        drive.listFiles(token, folderId).any { it.appId != null }
    }

    /**
     * The backup folder if it exists in Drive, without creating it. Also takes
     * over the name it has there now (the user may have renamed it in Drive).
     *
     * On a fresh install the id is unknown, so the folder is searched for among
     * the folders this app created: the one holding backup files, or else the
     * newest. The name is not used, so a renamed folder is still found.
     */
    private fun existingFolderId(token: String): String? {
        val known = prefs.folderId
        if (known != null) {
            val name = drive.folderName(token, known)
            if (name != null) return known.also { remember(known, name) }
        }
        val folders = drive.listFolders(token)
        val found = folders.firstOrNull { folder -> drive.listFiles(token, folder.id).any { it.appId != null } }
            ?: folders.firstOrNull()
            ?: return null
        remember(found.id, found.name)
        return found.id
    }

    private fun remember(folderId: String, name: String) {
        prefs.folderId = folderId
        if (name.isNotBlank()) prefs.folderName = name
        _status.value = readStatus()
    }

    override fun markBackupFinished() {
        prefs.lastBackupAt = System.currentTimeMillis()
        _status.value = readStatus()
    }

    /** Runs [action] per id. Stops at the first failure that would repeat for every file. */
    private inline fun runBatch(ids: Collection<String>, action: (String) -> Unit): BatchResult {
        val succeeded = mutableSetOf<String>()
        val failed = mutableSetOf<String>()
        for (id in ids) {
            try {
                action(id)
                succeeded += id
            } catch (e: BackupException) {
                if (e.reason != Reason.UNKNOWN) return BatchResult(succeeded, failed, stoppedBy = e)
                failed += id
            }
        }
        return BatchResult(succeeded, failed, stoppedBy = null)
    }

    private fun folderId(): String =
        prefs.folderId ?: throw BackupException(Reason.UNKNOWN, "prepareFolder() was not called")

    private fun folderName(): String = prefs.folderName ?: DEFAULT_FOLDER_NAME

    private fun readStatus() = BackupStatus(
        folderName = folderName(),
        lastBackupAt = prefs.lastBackupAt.takeIf { it > 0 },
    )

    private companion object {
        const val DEFAULT_FOLDER_NAME = "SecureNotes Backup"
        const val FILE_EXTENSION = ".note"
    }
}
