package com.example.securenotes.shared.domain.repository

import com.example.securenotes.shared.domain.model.NoteModel
import kotlinx.coroutines.flow.Flow

interface NoteRepository {
    fun getNotesStream(): Flow<List<NoteModel>>
    fun getRecentNotesStream(): Flow<List<NoteModel>>
    suspend fun getNotes(): List<NoteModel>
    suspend fun getNote(noteId: Int): NoteModel?
    suspend fun insertNote(noteModel: NoteModel): Long
    suspend fun updateNote(noteModel: NoteModel): Int
    /** Saves a copy of the note, titled [title], right beneath it. Returns the copy's id, or `null` if the note no longer exists. */
    suspend fun duplicateNote(noteId: Int, title: String, createdAt: Long): Int?
    suspend fun renameNote(noteId: Int, title: String, updatedAt: Long): Int
    suspend fun deleteNote(id: Int): Int
    suspend fun searchNotes(query: String): List<NoteModel>
    suspend fun reorderNotes(noteIds: List<Int>)
    suspend fun updateIsFavorite(noteId: Int, isFavorite: Boolean)
    suspend fun recordNoteOpened(noteId: Int)
}
