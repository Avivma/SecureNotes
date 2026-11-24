package com.example.securenotes.features.backup

import com.example.securenotes.features.backup.domain.model.BackupDestination
import com.example.securenotes.features.backup.domain.model.BackupNote
import com.example.securenotes.features.backup.domain.model.DriveFailure
import com.example.securenotes.features.backup.domain.model.RemoteBatch
import com.example.securenotes.features.backup.domain.model.RemoteNotes
import com.example.securenotes.features.backup.domain.repository.LocalBackupStore
import com.example.securenotes.features.backup.domain.repository.RemoteBackupStore
import com.example.securenotes.features.backup.domain.usecase.BackupNotesUseCase
import com.example.securenotes.features.backup.domain.usecase.RestoreNotesUseCase
import com.example.securenotes.features.backup.domain.usecase.ShouldOfferRestoreUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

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

    private inner class FakeLocal : LocalBackupStore {
        val dirty = mutableListOf<String>()
        val clean = mutableListOf<String>()
        val deleted = mutableListOf<String>()

        override suspend fun allNotes() = (dirty + clean).map(::note)
        override suspend fun notesNeedingBackup() = dirty.map(::note)
        override suspend fun deletedNoteUuids() = deleted.toSet()
        override fun observePendingChangesCount(): Flow<Int> = flowOf(dirty.size + deleted.size)
        override suspend fun markAllNeedingBackup() {
            dirty += clean
            clean.clear()
        }
        override suspend fun markBackedUp(uuids: Collection<String>) {
            dirty -= uuids.toSet()
            clean += uuids
        }
        override suspend fun clearDeleted(uuids: Collection<String>) {
            deleted -= uuids.toSet()
        }
        val restoredInserts = mutableListOf<BackupNote>()
        val restoredUpdates = mutableListOf<BackupNote>()
        override suspend fun applyRestore(toInsert: List<BackupNote>, toUpdate: List<BackupNote>) {
            restoredInserts += toInsert
            restoredUpdates += toUpdate
        }
    }

    private class FakeRemote : RemoteBackupStore {
        val files = mutableSetOf<String>()
        val deleteCalls = mutableListOf<String>()
        var folderIsNew = false
        var finished = false
        val inDrive = mutableListOf<BackupNote>()

        /** Upload this many notes, then fail with a network error. */
        var stopAfter: Int? = null

        var lastBackupAt: Long? = null
        override fun observeDestination(): Flow<BackupDestination> = flowOf(BackupDestination("f", lastBackupAt))
        override suspend fun setFolderName(name: String) = Unit
        override suspend fun prepare() = folderIsNew
        override suspend fun upload(notes: List<BackupNote>, onProgress: (Int, Int) -> Unit): RemoteBatch {
            val accepted = notes.take(stopAfter ?: notes.size).map { it.uuid }.toSet()
            files += accepted
            val stopped = if (accepted.size < notes.size) DriveFailure.NETWORK else null
            return RemoteBatch(accepted, emptySet(), stopped)
        }
        override suspend fun delete(uuids: Collection<String>): RemoteBatch {
            deleteCalls += uuids
            return RemoteBatch(uuids.toSet(), emptySet(), null)
        }
        override suspend fun hasBackup() = inDrive.isNotEmpty()
        override suspend fun download(onProgress: (Int, Int) -> Unit) = RemoteNotes(inDrive, unreadable = 0)
        override fun markBackupFinished() {
            finished = true
        }
    }
}
