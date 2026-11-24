package com.example.securenotes.features.backup.data.local

import com.example.securenotes.features.backup.domain.model.BackupNote
import com.example.securenotes.features.backup.domain.repository.LocalBackupStore
import com.example.securenotes.shared.data.db.BackupDao
import com.example.securenotes.shared.data.db.NoteEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class RoomLocalBackupStore @Inject constructor(
    private val dao: BackupDao,
) : LocalBackupStore {

    override suspend fun allNotes(): List<BackupNote> = dao.getAllNotes().map { it.toBackupNote() }

    override suspend fun notesNeedingBackup(): List<BackupNote> =
        dao.getNotesNeedingBackup().map { it.toBackupNote() }

    override suspend fun deletedNoteUuids(): Set<String> = dao.getDeletedNotes().map { it.uuid }.toSet()

    override fun observePendingChangesCount(): Flow<Int> = dao.observePendingChangesCount()

    override suspend fun markAllNeedingBackup() = dao.markAllNeedingBackup()

    override suspend fun markBackedUp(uuids: Collection<String>) =
        uuids.chunked(SQL_BATCH).forEach { dao.markBackedUp(it) }

    override suspend fun clearDeleted(uuids: Collection<String>) =
        uuids.chunked(SQL_BATCH).forEach { dao.clearDeletedNotes(it) }

    override suspend fun applyRestore(toInsert: List<BackupNote>, toUpdate: List<BackupNote>) {
        val localIds = dao.getAllNotes().associate { it.uuid to it.id }
        dao.applyRestore(
            inserts = toInsert.map { it.toEntity(id = 0) },
            updates = toUpdate.mapNotNull { note -> localIds[note.uuid]?.let { note.toEntity(id = it) } },
        )
    }

    private fun NoteEntity.toBackupNote() = BackupNote(
        uuid = uuid,
        title = title,
        content = content,
        plainContent = plainContent,
        lastModified = lastModified,
        createdAt = createdAt,
        isFavorite = isFavorite,
        sortOrder = sortOrder,
        lastOpenedAt = lastOpenedAt,
    )

    private fun BackupNote.toEntity(id: Int) = NoteEntity(
        id = id,
        uuid = uuid,
        title = title,
        content = content,
        plainContent = plainContent,
        lastModified = lastModified,
        createdAt = createdAt,
        isFavorite = isFavorite,
        sortOrder = sortOrder,
        lastOpenedAt = lastOpenedAt,
        needsBackup = false,
    )

    private companion object {
        /** SQLite limits how many `?` one statement can have. */
        const val SQL_BATCH = 500
    }
}
