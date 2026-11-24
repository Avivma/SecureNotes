package com.example.securenotes.features.backup

import com.example.securenotes.features.backup.domain.model.BackupDestination
import com.example.securenotes.features.backup.domain.model.BackupNote
import com.example.securenotes.features.backup.domain.model.DriveFailure
import com.example.securenotes.features.backup.domain.model.RemoteBatch
import com.example.securenotes.features.backup.domain.repository.LocalBackupStore
import com.example.securenotes.features.backup.domain.repository.RemoteBackupStore
import com.example.securenotes.features.backup.domain.usecase.BackupNotesUseCase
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
        override suspend fun applyRestore(toInsert: List<BackupNote>, toUpdate: List<BackupNote>) = Unit
    }

    private class FakeRemote : RemoteBackupStore {
        val files = mutableSetOf<String>()
        val deleteCalls = mutableListOf<String>()
        var folderIsNew = false
        var finished = false

        /** Upload this many notes, then fail with a network error. */
        var stopAfter: Int? = null

        override fun observeDestination(): Flow<BackupDestination> = flowOf(BackupDestination("f", null))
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
        override fun markBackupFinished() {
            finished = true
        }
    }
}
