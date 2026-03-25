package com.example.securenotes.shared.domain.usecase

import com.example.securenotes.shared.domain.repository.NoteRepository
import javax.inject.Inject

class ToggleFavoriteUseCase @Inject constructor(
    private val noteRepository: NoteRepository,
) {
    suspend operator fun invoke(noteId: Int, isFavorite: Boolean) =
        noteRepository.updateIsFavorite(noteId, isFavorite)
}
