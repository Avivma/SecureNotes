package com.example.securenotes.features.allnotes.domain.usecase

import com.example.securenotes.features.allnotes.domain.repository.AllNotesRepository
import com.example.securenotes.shared.domain.model.NoteModel
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ObserveAllNotesUseCase @Inject constructor(
    private val repo: AllNotesRepository,
) {
    operator fun invoke(): Flow<List<NoteModel>> = repo.getNotesStream()
}
