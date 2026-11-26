package com.example.securenotes.shared.domain.usecase

import com.example.securenotes.features.recordings.domain.CopyRecordingsUseCase
import com.example.securenotes.shared.domain.repository.NoteRepository
import javax.inject.Inject

/**
 * Saves a copy of a note as a new note: same text, formatting and voice
 * recordings, the title marked as a duplicate. The copy appears right beneath
 * the original, in the same section of the list.
 */
class DuplicateNoteUseCase @Inject constructor(
    private val noteRepository: NoteRepository,
    private val copyRecordings: CopyRecordingsUseCase,
) {
    /** Returns `false` if the note no longer exists. */
    suspend operator fun invoke(noteId: Int, now: Long = System.currentTimeMillis()): Boolean {
        val original = noteRepository.getNote(noteId) ?: return false
        val copyId = noteRepository.duplicateNote(noteId, titleOfCopy(original.title), now) ?: return false
        copyRecordings(fromNoteId = noteId, toNoteId = copyId)
        return true
    }

    companion object {
        const val COPY_SUFFIX = " - dup"

        /** An untitled note's copy stays untitled. */
        fun titleOfCopy(title: String): String = if (title.isEmpty()) "" else title + COPY_SUFFIX
    }
}
