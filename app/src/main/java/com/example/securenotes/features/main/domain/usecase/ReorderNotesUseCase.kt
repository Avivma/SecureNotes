package com.example.securenotes.features.main.domain.usecase

import com.example.securenotes.features.main.domain.repository.MainNoteRepository
import javax.inject.Inject

class ReorderNotesUseCase @Inject constructor(private val repo: MainNoteRepository) {
    suspend operator fun invoke(noteIds: List<Int>) = repo.reorderNotes(noteIds)
}
