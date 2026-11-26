package com.example.securenotes.features.backup

import android.util.Log
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.securenotes.backup.auth.GoogleDriveAuthManager
import com.example.securenotes.backup.service.GoogleDriveBackupService
import com.example.securenotes.backup.store.BackupPrefs
import com.example.securenotes.features.backup.data.dto.BackupNoteCodec
import com.example.securenotes.features.backup.data.dto.BackupReminderCodec
import com.example.securenotes.features.backup.data.local.RoomLocalBackupStore
import com.example.securenotes.features.backup.data.remote.DriveRemoteBackupStore
import com.example.securenotes.features.backup.domain.usecase.RestoreNotesUseCase
import com.example.securenotes.features.recordings.data.RecordingFiles
import com.example.securenotes.shared.data.db.NoteDatabase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * A manual, read-only check against the real Google Drive of the account the
 * app is connected to: downloads the backup folder and decodes every file.
 * It changes nothing, in Drive or on the phone.
 *
 * Skipped in normal test runs. Run it with:
 * `adb shell am instrument -w -e liveDrive true -e class <this class> <runner>`
 */
@RunWith(AndroidJUnit4::class)
class LiveDriveCheck {

    @Test
    fun backupFolder_downloadsAndDecodes() = runBlocking {
        val arguments = InstrumentationRegistry.getArguments()
        assumeTrue("Pass -e liveDrive true to run", arguments.getString("liveDrive") == "true")

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val prefs = BackupPrefs(context)
        val service = GoogleDriveBackupService(GoogleDriveAuthManager(context, prefs), prefs)

        val downloaded = service.downloadAll()
        val (reminderFiles, noteFiles) = downloaded.files.partition { BackupReminderCodec.isReminder(it.data) }
        val notes = noteFiles.map { BackupNoteCodec.decode(it.data) }
        val reminders = reminderFiles.map { BackupReminderCodec.decode(it.data) }

        Log.i(TAG, "files=${downloaded.files.size} reminders=${reminders.size} failed=${downloaded.failedCount}")
        notes.forEach { Log.i(TAG, "uuid=${it.uuid} titleLength=${it.title.length} textLength=${it.plainContent.length}") }
        assertEquals("every file downloaded", 0, downloaded.failedCount)
        assertEquals("file id matches the note inside", noteFiles.map { it.id }, notes.map { it.uuid })
        assertEquals("file id matches the reminder inside", reminderFiles.map { it.id }, reminders.map { it.uuid })
    }

    /**
     * The whole restore path (Drive download, merge rules, database write), but
     * into a throw-away in-memory database, so the app's real notes are not touched.
     */
    @Test
    fun restore_intoEmptyDatabase_bringsBackEveryNote() = runBlocking {
        val arguments = InstrumentationRegistry.getArguments()
        assumeTrue("Pass -e liveDrive true to run", arguments.getString("liveDrive") == "true")

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val prefs = BackupPrefs(context)
        val service = GoogleDriveBackupService(GoogleDriveAuthManager(context, prefs), prefs)
        val db = Room.inMemoryDatabaseBuilder(context, NoteDatabase::class.java).build()
        val recordingFiles = RecordingFiles(context)
        try {
            val remote = DriveRemoteBackupStore(service)
            val restore = RestoreNotesUseCase(RoomLocalBackupStore(db.backupDao(), recordingFiles), remote)
            val inDrive = service.downloadAll().files.size
            val recordingsInDrive = remote.listRecordings()

            val first = restore()
            Log.i(TAG, "restore 1: added=${first.added} updated=${first.updated} unreadable=${first.unreadable}")
            assertEquals(inDrive, first.added)
            assertEquals(0, first.unreadable)

            // Every recording was downloaded into a new sound file and attached to its restored note.
            // The files get new names, so the app's own recordings are not touched; they are removed below.
            Log.i(TAG, "restore 1: recordings added=${first.recordingsAdded} skipped=${first.recordingsSkipped} failed=${first.recordingsFailed}")
            assertEquals(recordingsInDrive.size, first.recordingsAdded)
            assertEquals(0, first.recordingsFailed)
            assertEquals(null, first.stoppedBy)
            val notesByUuid = db.backupDao().getAllNotes().associateBy { it.uuid }
            recordingsInDrive.forEach { inBackup ->
                val note = notesByUuid.getValue(inBackup.noteUuid)
                val restoredRecording = db.recordingDao().getForNote(note.id).single { it.uuid == inBackup.uuid }
                assertEquals(inBackup.sizeBytes, recordingFiles.fileNamed(restoredRecording.fileName).length())
                assertEquals(inBackup.durationMs, restoredRecording.durationMs)
                assertEquals("a restored recording counts as backed up", false, restoredRecording.needsBackup)
            }

            val restored = db.backupDao().getAllNotes()
            val restoredReminders = db.backupDao().getAllReminders()
            Log.i(TAG, "restored notes=${restored.size} reminders=${restoredReminders.size}")
            assertEquals(inDrive, restored.size + restoredReminders.size)
            assertTrue("restored reminders count as backed up", restoredReminders.none { it.needsBackup })
            assertTrue("restored notes count as backed up", restored.none { it.needsBackup })
            assertTrue("formatting JSON came back", restored.all { it.content.startsWith("{") && it.plainContent.isNotEmpty() })

            // An older copy on the phone is replaced by the backup; a second restore changes nothing.
            val stale = restored.first()
            db.backupDao().updateNotes(listOf(stale.copy(title = "stale", lastModified = stale.lastModified - 1)))
            val second = restore()
            Log.i(TAG, "restore 2: added=${second.added} updated=${second.updated} kept=${second.keptLocal}")
            assertEquals(0, second.added)
            assertEquals(1, second.updated)
            assertEquals("recordings already here are not downloaded again", 0, second.recordingsAdded)
            assertEquals(stale.title, db.backupDao().getAllNotes().first { it.uuid == stale.uuid }.title)
            assertTrue(restore().nothingChanged)
        } finally {
            db.backupDao().getAllNotes()
                .flatMap { db.recordingDao().getForNote(it.id) }
                .forEach { recordingFiles.fileNamed(it.fileName).delete() }
            db.close()
        }
    }

    /**
     * Lists the recordings in Drive and downloads the smallest into a throw-away
     * file. The download is checked against Drive's checksum inside the Drive code,
     * so finishing without an error means it arrived complete.
     */
    @Test
    fun recordings_areListed_andOneDownloadsComplete() = runBlocking {
        val arguments = InstrumentationRegistry.getArguments()
        assumeTrue("Pass -e liveDrive true to run", arguments.getString("liveDrive") == "true")

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val prefs = BackupPrefs(context)
        val remote = DriveRemoteBackupStore(GoogleDriveBackupService(GoogleDriveAuthManager(context, prefs), prefs))

        val recordings = remote.listRecordings()
        val noteUuids = remote.download { _, _ -> }.notes.map { it.uuid }.toSet()
        Log.i(TAG, "recordings in Drive=${recordings.size} bytes=${recordings.sumOf { it.sizeBytes }}")
        assertTrue("every recording names a note that is in the backup", recordings.all { it.noteUuid in noteUuids })
        assertEquals("no recording twice", recordings.size, recordings.map { it.uuid }.toSet().size)

        val smallest = recordings.minByOrNull { it.sizeBytes } ?: return@runBlocking
        val target = File.createTempFile("live-check", ".m4a", context.cacheDir)
        try {
            remote.downloadRecording(smallest, target)
            Log.i(TAG, "downloaded ${target.length()} of ${smallest.sizeBytes} bytes")
            assertEquals(smallest.sizeBytes, target.length())
        } finally {
            target.delete()
        }
    }

    /**
     * A fresh install knows neither the folder's id nor its name. Simulated with a
     * second, empty settings file that holds only the account and a wrong folder
     * name: the folder must still be found, and its real name taken over.
     */
    @Test
    fun freshInstall_findsTheBackupFolder_withoutKnowingItsName() = runBlocking {
        val arguments = InstrumentationRegistry.getArguments()
        assumeTrue("Pass -e liveDrive true to run", arguments.getString("liveDrive") == "true")

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val real = BackupPrefs(context)
        val fresh = BackupPrefs(context, "drive_backup_fresh_install_check")
        try {
            fresh.clear()
            fresh.accountEmail = real.accountEmail
            fresh.folderName = "A name the folder never had"
            val service = GoogleDriveBackupService(GoogleDriveAuthManager(context, fresh), fresh)

            assertTrue("backup found", service.backupExists())
            Log.i(TAG, "fresh install: sameFolder=${fresh.folderId == real.folderId} nameLength=${fresh.folderName?.length}")
            assertEquals("the same folder the app backs up to", real.folderId, fresh.folderId)
            assertTrue("the wrong name was replaced", service.status.value.folderName != "A name the folder never had")
            assertEquals(service.downloadAll().files.size, GoogleDriveBackupService(GoogleDriveAuthManager(context, real), real).downloadAll().files.size)
        } finally {
            fresh.clear()
        }
    }

    /**
     * Writes to Drive, so it needs its own switch (`-e liveDriveWrite true`): uploads
     * every backup file again with exactly the content it already has. The upload
     * only succeeds if Drive's checksum of the stored file matches what was sent.
     */
    @Test
    fun reuploadingSameContent_passesTheChecksumCheck() = runBlocking {
        val arguments = InstrumentationRegistry.getArguments()
        assumeTrue("Pass -e liveDriveWrite true to run", arguments.getString("liveDriveWrite") == "true")

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val prefs = BackupPrefs(context)
        val service = GoogleDriveBackupService(GoogleDriveAuthManager(context, prefs), prefs)

        val before = service.downloadAll().files
        val result = service.upload(before)
        Log.i(TAG, "reupload: ok=${result.succeededIds.size} failed=${result.failedIds.size} stopped=${result.stoppedBy?.message}")
        assertEquals(before.map { it.id }.toSet(), result.succeededIds)

        val after = service.downloadAll().files
        assertEquals("no file was added or lost", before.size, after.size)
        assertTrue("content unchanged", before.all { old -> after.any { it.id == old.id && it.data.contentEquals(old.data) } })
    }

    private companion object {
        const val TAG = "LiveDriveCheck"
    }
}
