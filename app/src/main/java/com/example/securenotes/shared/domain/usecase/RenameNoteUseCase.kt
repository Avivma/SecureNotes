package com.example.securenotes.shared.domain.usecase

import com.example.securenotes.shared.domain.repository.NoteRepository
import javax.inject.Inject

/** Changes only a note's title, from outside the editor. Counts as an edit of the note. */
class RenameNoteUseCase @Inject constructor(
    private val noteRepository: NoteRepository,
) {
    /** Returns `false` if the note no longer exists. */
    suspend operator fun invoke(noteId: Int, title: String, now: Long = System.currentTimeMillis()): Boolean =
        noteRepository.renameNote(noteId, title.trim(), now) > 0
}
