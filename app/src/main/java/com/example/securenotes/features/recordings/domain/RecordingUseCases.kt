package com.example.securenotes.features.recordings.domain

import com.example.securenotes.shared.data.richtext.RecordingToken
import com.example.securenotes.shared.data.richtext.RichContentJson
import com.example.securenotes.shared.domain.model.NoteModel
import com.example.securenotes.shared.domain.repository.NoteRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

class ObserveRecordingsUseCase @Inject constructor(private val repository: RecordingRepository) {
    operator fun invoke(noteId: Int): Flow<List<Recording>> = repository.observeRecordings(noteId)
}

/**
 * Every note that has recordings, with them. The note with the newest
 * recording comes first. Recordings whose note is gone are left out.
 */
class ObserveRecordingsByNoteUseCase @Inject constructor(
    private val repository: RecordingRepository,
    private val noteRepository: NoteRepository,
) {
    operator fun invoke(): Flow<List<NoteRecordings>> =
        combine(repository.observeAllRecordings(), noteRepository.getNotesStream()) { recordings, notes ->
            groupByNote(recordings, notes.associate { it.id to it.title })
        }

    companion object {
        fun groupByNote(recordings: List<Recording>, noteTitles: Map<Int, String>): List<NoteRecordings> =
            recordings
                .groupBy { it.noteId }
                .mapNotNull { (noteId, ofNote) -> noteTitles[noteId]?.let { NoteRecordings(noteId, it, ofNote) } }
                .sortedByDescending { group -> group.recordings.maxOf { it.createdAt } }
    }
}

/**
 * The note that takes a recording made from the Recordings tab when the user
 * picked no note for it: the note titled [TITLE], made when there is none.
 */
class DefaultRecordingsNoteUseCase @Inject constructor(private val noteRepository: NoteRepository) {
    suspend operator fun invoke(now: Long = System.currentTimeMillis()): Int =
        noteRepository.getNotes().firstOrNull { it.title == TITLE }?.id
            ?: noteRepository.insertNote(
                NoteModel(title = TITLE, content = "", updatedAt = now, creationTime = now),
            ).toInt()

    companion object {
        const val TITLE = "Default"
    }
}

/**
 * Deletes a recording in full: its sound, its texts, and its line in the text
 * of the note it belongs to, if the note shows it there.
 */
class DeleteRecordingUseCase @Inject constructor(
    private val repository: RecordingRepository,
    private val noteRepository: NoteRepository,
) {
    suspend operator fun invoke(recordingId: Int) {
        val recording = repository.get(recordingId)
        repository.delete(recordingId)
        if (recording != null) removeFromNoteText(recording)
    }

    private suspend fun removeFromNoteText(recording: Recording) {
        val note = noteRepository.getNote(recording.noteId) ?: return
        if (recording.uuid.isEmpty() || !note.richContentJson.contains(recording.uuid)) return
        val content = RecordingToken.removedFrom(RichContentJson.decodeOrWrapPlain(note.richContentJson), recording.uuid)
            ?: return
        noteRepository.updateNote(
            note.copy(content = RecordingToken.toPlain(content.text), richContentJson = RichContentJson.encode(content)),
        )
    }
}

/** For a note that is being deleted: its recordings go with it. */
class DeleteNoteRecordingsUseCase @Inject constructor(private val repository: RecordingRepository) {
    suspend operator fun invoke(noteId: Int) = repository.deleteAllOf(noteId)
}

/**
 * For a duplicated note: the copy gets its own copies of the recordings.
 * Returns the uuid of each copy by the uuid of its original.
 */
class CopyRecordingsUseCase @Inject constructor(private val repository: RecordingRepository) {
    suspend operator fun invoke(fromNoteId: Int, toNoteId: Int): Map<String, String> =
        repository.copyAll(fromNoteId, toNoteId)
}
