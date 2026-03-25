package com.example.securenotes.features.allnotes.data

import com.example.securenotes.features.allnotes.domain.repository.AllNotesRepository
import com.example.securenotes.shared.domain.model.NoteModel
import com.example.securenotes.shared.domain.repository.NoteRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class AllNotesRepositoryImp @Inject constructor(
    private val noteRepository: NoteRepository,
) : AllNotesRepository {

    override fun getNotesStream(): Flow<List<NoteModel>> {
        return noteRepository.getNotesStream()
    }

    override suspend fun reorderNotes(noteIds: List<Int>) {
        noteRepository.reorderNotes(noteIds)
    }
}
