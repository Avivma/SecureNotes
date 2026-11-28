package com.example.securenotes.shared.domain.usecase

import com.example.securenotes.features.recordings.domain.CopyRecordingsUseCase
import com.example.securenotes.shared.data.richtext.RecordingToken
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
        val copyUuidByOriginal = copyRecordings(fromNoteId = noteId, toNoteId = copyId)
        pointTextAtCopies(copyId, copyUuidByOriginal)
        return true
    }

    /** Recordings shown inside the text: the copy's text must show its own, not the original's. */
    private suspend fun pointTextAtCopies(copyId: Int, copyUuidByOriginal: Map<String, String>) {
        if (copyUuidByOriginal.isEmpty()) return
        val copy = noteRepository.getNote(copyId) ?: return
        val text = RecordingToken.withUuidsReplaced(copy.richContentJson, copyUuidByOriginal)
        if (text != copy.richContentJson) noteRepository.updateNote(copy.copy(richContentJson = text))
    }

    companion object {
        const val COPY_SUFFIX = " - dup"

        /** An untitled note's copy stays untitled. */
        fun titleOfCopy(title: String): String = if (title.isEmpty()) "" else title + COPY_SUFFIX
    }
}
