package com.example.securenotes.features.recent.domain.usecase

import com.example.securenotes.features.recent.domain.repository.RecentNotesRepository
import com.example.securenotes.shared.domain.model.NoteModel
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ObserveRecentNotesUseCase @Inject constructor(
    private val repo: RecentNotesRepository,
) {
    operator fun invoke(): Flow<List<NoteModel>> = repo.getRecentNotesStream()
}
