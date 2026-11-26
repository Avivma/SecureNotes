package com.example.securenotes.features.backup

import com.example.securenotes.features.backup.domain.model.BackupDestination
import com.example.securenotes.features.backup.domain.model.BackupNote
import com.example.securenotes.features.backup.domain.model.BackupRecording
import com.example.securenotes.features.backup.domain.model.BackupReminder
import com.example.securenotes.features.backup.domain.model.DriveFailure
import com.example.securenotes.features.backup.domain.model.DriveFailureException
import com.example.securenotes.features.backup.domain.model.RemoteBatch
import com.example.securenotes.features.backup.domain.model.RemoteNotes
import com.example.securenotes.features.backup.domain.model.RemoteRecording
import com.example.securenotes.features.backup.domain.model.RestorePlan
import com.example.securenotes.features.backup.domain.repository.ConnectionInfo
import com.example.securenotes.features.backup.domain.repository.LocalBackupStore
import com.example.securenotes.features.backup.domain.repository.RemoteBackupStore
import com.example.securenotes.features.backup.domain.usecase.BackupNotesUseCase
import com.example.securenotes.features.backup.domain.usecase.RecordingsWaitingOnMobileDataUseCase
import com.example.securenotes.features.backup.domain.usecase.RestoreNotesUseCase
import com.example.securenotes.features.backup.domain.usecase.ShouldOfferRestoreUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BackupNotesUseCaseTest {

    private val local = FakeLocal()
    private val remote = FakeRemote()
    private val backUp = BackupNotesUseCase(local, remote)

    @Test
    fun uploadsChangedNotes_removesDeletedOnes_andClearsBoth() = runBlocking {
        local.dirty += listOf("a", "b")
        local.deleted += "gone"

        val result = backUp()

        assertEquals(setOf("a", "b"), remote.files)
        assertEquals(listOf("gone"), remote.deleteCalls)
        assertTrue(local.dirty.isEmpty() && local.deleted.isEmpty())
        assertTrue(result.isComplete && remote.finished)
        assertEquals(2, result.uploaded)
        assertEquals(1, result.deleted)
    }

    @Test
    fun newFolder_uploadsEveryNote_notOnlyChangedOnes() = runBlocking {
        local.clean += listOf("old1", "old2")
        local.dirty += "new"
        remote.folderIsNew = true

        backUp()

        assertEquals(setOf("old1", "old2", "new"), remote.files)
    }

    @Test
    fun stoppedHalfWay_keepsTheRestForNextTime_andIsNotMarkedFinished() = runBlocking {
        local.dirty += listOf("a", "b", "c")
        local.deleted += "gone"
        remote.stopAfter = 1

        val result = backUp()

        assertEquals(DriveFailure.NETWORK, result.stoppedBy)
        assertEquals(listOf("b", "c"), local.dirty)
        assertEquals(listOf("gone"), local.deleted)
        assertFalse(remote.finished)
    }

    @Test
    fun restore_addsMissingNotes_updatesOlderOnes_andSkipsDeletedOnes() = runBlocking {
        local.clean += listOf("same", "older-here")
        local.deleted += "deleted-here"
        remote.inDrive += listOf(
            note("same"),
            note("older-here").copy(lastModified = 9),
            note("only-in-drive"),
            note("deleted-here"),
            // The same note twice: the later edit counts.
            note("twice").copy(lastModified = 1, title = "old"),
            note("twice").copy(lastModified = 5, title = "new"),
        )

        val result = RestoreNotesUseCase(local, remote)()

        assertEquals(listOf("only-in-drive", "twice"), local.restoredInserts.map { it.uuid })
        assertEquals("new", local.restoredInserts.last().title)
        assertEquals(listOf("older-here"), local.restoredUpdates.map { it.uuid })
        assertEquals(2, result.added)
        assertEquals(1, result.updated)
        assertEquals(1, result.keptLocal)
    }

    @Test
    fun changedReminders_areUploadedWithTheNotes_andMarkedBackedUp() = runBlocking {
        local.dirty += "note"
        local.dirtyReminders += listOf("r1", "r2")

        val result = backUp()

        assertEquals(setOf("note", "r1", "r2"), remote.files)
        assertTrue(local.dirtyReminders.isEmpty())
        assertEquals(3, result.uploaded)
        assertTrue(result.isComplete)
    }

    @Test
    fun restore_bringsReminders_byTheSameRulesAsNotes() = runBlocking {
        local.cleanReminders += listOf("same", "older-here")
        local.deleted += "deleted-here"
        remote.remindersInDrive += listOf(
            reminder("same"),
            reminder("older-here").copy(lastModified = 9, text = "newer text"),
            reminder("only-in-drive"),
            reminder("deleted-here"),
        )

        val result = RestoreNotesUseCase(local, remote)()

        assertEquals(listOf("only-in-drive"), local.restoredReminderInserts.map { it.uuid })
        assertEquals(listOf("newer text"), local.restoredReminderUpdates.map { it.text })
        assertEquals(1, result.added)
        assertEquals(1, result.updated)
        assertEquals(1, result.keptLocal)
    }

    @Test
    fun recordings_areUploadedAfterTheNotes_andMarkedBackedUp() = runBlocking {
        local.dirty += "note"
        local.dirtyRecordings += listOf("rec1", "rec2")
        local.deleted += "old-recording"

        val result = backUp()

        assertEquals(listOf("notes", "recordings", "delete"), remote.calls)
        assertEquals(setOf("rec1", "rec2"), remote.recordingFiles)
        assertTrue(local.dirtyRecordings.isEmpty())
        assertEquals(listOf("old-recording"), remote.deleteCalls)
        assertEquals(3, result.uploaded)
        assertTrue(result.isComplete && remote.finished)
    }

    @Test
    fun recordingsStoppedHalfWay_keepTheRest_andNothingIsDeletedYet() = runBlocking {
        local.dirty += "note"
        local.dirtyRecordings += listOf("rec1", "rec2", "rec3")
        local.deleted += "gone"
        remote.stopRecordingsAfter = 1

        val result = backUp()

        assertEquals(DriveFailure.STORAGE_FULL, result.stoppedBy)
        assertEquals(2, result.uploaded)
        assertEquals(listOf("rec2", "rec3"), local.dirtyRecordings)
        assertTrue(local.dirty.isEmpty())
        assertEquals(listOf("gone"), local.deleted)
        assertFalse(remote.finished)
    }

    @Test
    fun restore_bringsRecordings_ofNotesThatAreOnThePhone() = runBlocking {
        local.clean += "note-here"
        local.cleanRecordings += "already-here"
        local.deleted += "deleted-here"
        remote.inDrive += listOf(note("note-here"), note("note-from-drive"))
        remote.recordingsInDrive += listOf(
            remoteRecording("already-here", note = "note-here"),
            remoteRecording("deleted-here", note = "note-here"),
            remoteRecording("new-1", note = "note-here"),
            // Its note arrives in this same restore.
            remoteRecording("new-2", note = "note-from-drive"),
            remoteRecording("orphan", note = "note-nowhere"),
        )

        val result = RestoreNotesUseCase(local, remote)()

        assertEquals(listOf("new-1", "new-2"), local.restoredRecordings)
        assertEquals(2, result.recordingsAdded)
        assertEquals(1, result.recordingsSkipped)
        assertEquals(0, result.recordingsFailed)
        assertFalse(result.nothingChanged)
    }

    @Test
    fun restore_oneBadRecordingDoesNotStopTheOthers_butNoInternetDoes() = runBlocking {
        local.clean += "n"
        remote.recordingsInDrive += listOf("r1", "r2", "r3", "r4").map { remoteRecording(it, note = "n") }
        remote.failingDownloads["r1"] = DriveFailure.UNKNOWN
        remote.failingDownloads["r3"] = DriveFailure.NETWORK

        val result = RestoreNotesUseCase(local, remote)()

        assertEquals(listOf("r2"), local.restoredRecordings)
        assertEquals(1, result.recordingsFailed)
        assertEquals(DriveFailure.NETWORK, result.stoppedBy)
        assertTrue("no half-downloaded files stay behind", local.downloadFiles.none { it.exists() })
    }

    @Test
    fun recordingsOnMobileData_askFirst_onlyWhenALotIsWaiting() = runBlocking {
        val connection = object : ConnectionInfo {
            var metered = true
            override fun isMetered() = metered
        }
        val waiting = RecordingsWaitingOnMobileDataUseCase(local, connection)
        local.dirtyRecordings += "small"
        assertEquals("little waiting", null, waiting())

        local.recordingSize = 11L * 1024 * 1024
        assertEquals(11L * 1024 * 1024, waiting())

        connection.metered = false
        assertEquals("on Wi-Fi", null, waiting())
    }

    @Test
    fun restoreIsOffered_onlyWhenDriveHasABackup_andThisInstallNeverBackedUp() = runBlocking {
        val shouldOffer = ShouldOfferRestoreUseCase(remote)
        assertFalse("empty Drive", shouldOffer())

        remote.inDrive += note("a")
        assertTrue("backup in Drive, none made here", shouldOffer())

        remote.lastBackupAt = 123L
        assertFalse("this install already backed up", shouldOffer())
    }

    @Test
    fun nothingChanged_isReportedAsNothingToDo() = runBlocking {
        assertTrue(backUp().nothingToDo)
    }

    private fun note(uuid: String) = BackupNote(uuid, uuid, uuid, uuid, 1, 1, false, 0, 0)

    private fun reminder(uuid: String) = BackupReminder(uuid, text = uuid, remindAt = 100, createdAt = 1, lastModified = 1)

    private fun remoteRecording(uuid: String, note: String) =
        RemoteRecording(uuid, noteUuid = note, durationMs = 1_000, createdAt = 1, sizeBytes = 10)

    private inner class FakeLocal : LocalBackupStore {
        val dirtyRecordings = mutableListOf<String>()
        val cleanRecordings = mutableListOf<String>()
        val restoredRecordings = mutableListOf<String>()
        val downloadFiles = mutableListOf<File>()

        /** What each waiting recording's sound file weighs. */
        var recordingSize = 100L

        override suspend fun recordingsNeedingBackup() = dirtyRecordings.map { uuid ->
            val file = object : File("$uuid.m4a") {
                override fun length() = recordingSize
            }
            BackupRecording(uuid, noteUuid = "note", noteTitle = "title", durationMs = 1_000, createdAt = 1, file = file)
        }
        override suspend fun recordingUuids() = (dirtyRecordings + cleanRecordings + restoredRecordings).toSet()
        override fun newRecordingDownloadFile(): File =
            File.createTempFile("recording", ".part").also { downloadFiles += it }
        override suspend fun addRestoredRecording(recording: RemoteRecording, downloaded: File): Boolean {
            restoredRecordings += recording.uuid
            downloaded.delete()
            return true
        }

        val dirty = mutableListOf<String>()
        val clean = mutableListOf<String>()
        val deleted = mutableListOf<String>()
        val dirtyReminders = mutableListOf<String>()
        val cleanReminders = mutableListOf<String>()

        override suspend fun allNotes() = (dirty + clean).map(::note) + restoredInserts
        override suspend fun notesNeedingBackup() = dirty.map(::note)
        override suspend fun allReminders() = (dirtyReminders + cleanReminders).map(::reminder)
        override suspend fun remindersNeedingBackup() = dirtyReminders.map(::reminder)
        override suspend fun deletedNoteUuids() = deleted.toSet()
        override fun observePendingChangesCount(): Flow<Int> = flowOf(dirty.size + deleted.size)
        override suspend fun markAllNeedingBackup() {
            dirty += clean
            clean.clear()
        }
        override suspend fun markBackedUp(uuids: Collection<String>) {
            clean += dirty.filter { it in uuids }
            dirty -= uuids.toSet()
            cleanReminders += dirtyReminders.filter { it in uuids }
            dirtyReminders -= uuids.toSet()
            cleanRecordings += dirtyRecordings.filter { it in uuids }
            dirtyRecordings -= uuids.toSet()
        }
        override suspend fun clearDeleted(uuids: Collection<String>) {
            deleted -= uuids.toSet()
        }
        val restoredInserts = mutableListOf<BackupNote>()
        val restoredUpdates = mutableListOf<BackupNote>()
        val restoredReminderInserts = mutableListOf<BackupReminder>()
        val restoredReminderUpdates = mutableListOf<BackupReminder>()
        override suspend fun applyRestore(plan: RestorePlan) {
            restoredInserts += plan.toInsert
            restoredUpdates += plan.toUpdate
            restoredReminderInserts += plan.remindersToInsert
            restoredReminderUpdates += plan.remindersToUpdate
        }
    }

    private class FakeRemote : RemoteBackupStore {
        val files = mutableSetOf<String>()
        val deleteCalls = mutableListOf<String>()
        var folderIsNew = false
        var finished = false
        val inDrive = mutableListOf<BackupNote>()
        val remindersInDrive = mutableListOf<BackupReminder>()

        /** Upload this many notes, then fail with a network error. */
        var stopAfter: Int? = null

        /** The order the backup steps were asked for. */
        val calls = mutableListOf<String>()
        val recordingFiles = mutableSetOf<String>()
        val recordingsInDrive = mutableListOf<RemoteRecording>()
        val failingDownloads = mutableMapOf<String, DriveFailure>()

        /** Upload this many recordings, then fail because Drive is full. */
        var stopRecordingsAfter: Int? = null

        override suspend fun uploadRecordings(
            recordings: List<BackupRecording>,
            onProgress: (Int, Int) -> Unit,
        ): RemoteBatch {
            calls += "recordings"
            val all = recordings.map { it.uuid }
            val accepted = all.take(stopRecordingsAfter ?: all.size).toSet()
            recordingFiles += accepted
            return RemoteBatch(accepted, emptySet(), if (accepted.size < all.size) DriveFailure.STORAGE_FULL else null)
        }
        override suspend fun listRecordings() = recordingsInDrive.toList()
        override suspend fun downloadRecording(recording: RemoteRecording, into: File) {
            into.writeText("partly downloaded")
            failingDownloads[recording.uuid]?.let { throw DriveFailureException(it) }
        }

        var lastBackupAt: Long? = null
        override fun observeDestination(): Flow<BackupDestination> = flowOf(BackupDestination("f", lastBackupAt))
        override suspend fun setFolderName(name: String) = Unit
        override suspend fun prepare() = folderIsNew
        override suspend fun upload(
            notes: List<BackupNote>,
            reminders: List<BackupReminder>,
            onProgress: (Int, Int) -> Unit,
        ): RemoteBatch {
            calls += "notes"
            val all = notes.map { it.uuid } + reminders.map { it.uuid }
            val accepted = all.take(stopAfter ?: all.size).toSet()
            files += accepted
            val stopped = if (accepted.size < all.size) DriveFailure.NETWORK else null
            return RemoteBatch(accepted, emptySet(), stopped)
        }
        override suspend fun delete(uuids: Collection<String>): RemoteBatch {
            calls += "delete"
            deleteCalls += uuids
            return RemoteBatch(uuids.toSet(), emptySet(), null)
        }
        override suspend fun hasBackup() = inDrive.isNotEmpty()
        override suspend fun download(onProgress: (Int, Int) -> Unit) =
            RemoteNotes(inDrive, unreadable = 0, reminders = remindersInDrive)
        override fun markBackupFinished() {
            finished = true
        }
    }
}
