package com.example.securenotes.features.allnotes.domain.usecase

import com.example.securenotes.features.allnotes.domain.repository.AllNotesRepository
import javax.inject.Inject

class ReorderNotesUseCase @Inject constructor(
    private val repo: AllNotesRepository,
) {
    suspend operator fun invoke(noteIds: List<Int>) = repo.reorderNotes(noteIds)
}
