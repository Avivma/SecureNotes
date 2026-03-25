package com.example.securenotes.features.allnotes.domain.repository

import com.example.securenotes.shared.domain.model.NoteModel
import kotlinx.coroutines.flow.Flow

interface AllNotesRepository {
    fun getNotesStream(): Flow<List<NoteModel>>
    suspend fun reorderNotes(noteIds: List<Int>)
}
