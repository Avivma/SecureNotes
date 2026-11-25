package com.example.securenotes.shared.data

import com.example.securenotes.shared.data.db.NoteDao
import com.example.securenotes.shared.data.db.NoteEntity
import com.example.securenotes.shared.data.model.NoteModelConverter
import com.example.securenotes.shared.domain.model.NoteModel
import com.example.securenotes.shared.domain.repository.NoteRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class NoteRepositoryImp @Inject constructor(
    private val noteDao: NoteDao
) : NoteRepository {

    override fun getNotesStream(): Flow<List<NoteModel>> {
        return noteDao.getNotesStream().map { notes -> notes.map(NoteModelConverter::dbToDomain) }
    }

    override fun getRecentNotesStream(): Flow<List<NoteModel>> {
        return noteDao.getRecentNotesStream().map { notes -> notes.map(NoteModelConverter::dbToDomain) }
    }

    override suspend fun getNotes(): List<NoteModel> {
        return noteDao.getNotes().map { notes -> NoteModelConverter.dbToDomain(notes) }
    }

    override suspend fun getNote(noteId: Int): NoteModel? {
        val note = noteDao.getNote(noteId)
        if (note == null) return null
        return NoteModelConverter.dbToDomain(note)
    }

    override suspend fun insertNote(noteModel: NoteModel): Long {
        val note = NoteModelConverter.domainToDb(noteModel)
        val newId = noteDao.insertNote(note)
        noteDao.updateSortOrder(newId.toInt(), newId.toInt())
        return newId
    }

    override suspend fun updateNote(noteModel: NoteModel): Int {
        // `notes.content` stores rich JSON when present; plain text only as a
        // fallback for legacy or empty notes. `notes.plainContent` always
        // mirrors the displayed text — it's the search/preview source.
        val contentColumn = if (noteModel.richContentJson.isNotEmpty()) {
            noteModel.richContentJson
        } else {
            noteModel.content
        }
        return noteDao.updateNote(
            id = noteModel.id,
            title = noteModel.title,
            content = contentColumn,
            plainContent = noteModel.content,
            lastModified = noteModel.updatedAt,
        )
    }

    override suspend fun duplicateNote(noteId: Int, title: String, createdAt: Long): Boolean =
        noteDao.duplicateNote(noteId, title, createdAt) != null

    override suspend fun renameNote(noteId: Int, title: String, updatedAt: Long): Int =
        noteDao.updateTitle(noteId, title, updatedAt)

    override suspend fun deleteNote(id: Int): Int {
        return noteDao.deleteNote(id)
    }

    override suspend fun searchNotes(query: String): List<NoteModel> {
        val notes: List<NoteEntity> = noteDao.searchNotes(query)
        if (notes.isEmpty()) return emptyList()
        return notes.map { NoteModelConverter.dbToDomain(it) }
    }

    override suspend fun reorderNotes(noteIds: List<Int>) {
        noteIds.forEachIndexed { index, id ->
            noteDao.updateSortOrder(id, index)
        }
    }

    override suspend fun updateIsFavorite(noteId: Int, isFavorite: Boolean) {
        if (!isFavorite) {
            // Unfavorited → place at top of "others" list
            noteDao.incrementSortOrders(isFavorite = false)
            noteDao.updateIsFavoriteAndSortOrder(noteId, false, 0)
        } else {
            val notesInTargetSection = noteDao.getNotesByFavoriteStatus(isFavorite)
            val newSortOrder = notesInTargetSection.size
            noteDao.updateIsFavoriteAndSortOrder(noteId, isFavorite, newSortOrder)
        }
    }

    override suspend fun recordNoteOpened(noteId: Int) {
        noteDao.updateLastOpenedAt(noteId, System.currentTimeMillis())
    }
}
