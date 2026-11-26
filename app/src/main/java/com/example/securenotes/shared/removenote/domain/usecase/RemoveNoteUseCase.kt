package com.example.securenotes.shared.removenote.domain.usecase

import com.example.securenotes.features.recordings.domain.DeleteNoteRecordingsUseCase
import com.example.securenotes.shared.removenote.domain.repository.RemoveNoteRepository
import javax.inject.Inject

/** Deletes a note together with its voice recordings. */
class RemoveNoteUseCase @Inject constructor(
    private val repository: RemoveNoteRepository,
    private val deleteNoteRecordings: DeleteNoteRecordingsUseCase,
) {
    suspend operator fun invoke(id: Int): Boolean {
        if (id <= 0) {
            return true
        }
        if (!repository.deleteNote(id)) return false
        deleteNoteRecordings(id)
        return true
    }
}
