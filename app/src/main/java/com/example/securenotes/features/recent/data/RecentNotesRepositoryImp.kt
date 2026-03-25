package com.example.securenotes.features.recent.data

import com.example.securenotes.features.recent.domain.repository.RecentNotesRepository
import com.example.securenotes.shared.domain.model.NoteModel
import com.example.securenotes.shared.domain.repository.NoteRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class RecentNotesRepositoryImp @Inject constructor(
    private val noteRepository: NoteRepository,
) : RecentNotesRepository {

    override fun getRecentNotesStream(): Flow<List<NoteModel>> {
        return noteRepository.getRecentNotesStream()
    }
}
