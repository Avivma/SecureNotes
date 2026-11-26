package com.example.securenotes.features.recordings.domain

import kotlinx.coroutines.flow.Flow
import java.io.File

/** A voice recording attached to a note. */
data class Recording(
    val id: Int,
    val noteId: Int,
    /** The sound file, in the app's private storage. */
    val file: File,
    val durationMs: Long,
    /** Epoch millis. */
    val createdAt: Long,
)

/** The recordings of one note, for the list of all recordings. */
data class NoteRecordings(
    val noteId: Int,
    val noteTitle: String,
    /** Oldest first; never empty. */
    val recordings: List<Recording>,
)

/** The recordings of each note: the list in the database and the sound files. */
interface RecordingRepository {
    /** Oldest first. */
    fun observeRecordings(noteId: Int): Flow<List<Recording>>

    /** The recordings of every note, oldest first. */
    fun observeAllRecordings(): Flow<List<Recording>>

    /** A new, not yet existing file to record into. It becomes a recording with [add], or is dropped with [discard]. */
    fun newFile(): File

    suspend fun add(noteId: Int, file: File, durationMs: Long)

    /** Deletes a file from [newFile] that did not become a recording. */
    fun discard(file: File)

    suspend fun delete(recordingId: Int)

    suspend fun deleteAllOf(noteId: Int)

    /** Gives [toNoteId] its own copies of the recordings of [fromNoteId]. */
    suspend fun copyAll(fromNoteId: Int, toNoteId: Int)
}
