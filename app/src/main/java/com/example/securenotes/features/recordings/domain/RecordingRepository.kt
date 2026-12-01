package com.example.securenotes.features.recordings.domain

import kotlinx.coroutines.flow.Flow
import java.io.File

/**
 * How a recording is shown inside a note's text. Small: one line with play,
 * the bar, delete (and the summary beneath). Normal: the whole item, with its
 * message closed or open. What the message was is kept while it is small, so
 * making it normal again brings back the same.
 */
data class InlineState(
    val isSmall: Boolean = true,
    val isMessageOpen: Boolean = false,
) {
    fun toInt(): Int = (if (isSmall) 0 else NORMAL) or (if (isMessageOpen) OPEN else 0)

    companion object {
        private const val NORMAL = 1
        private const val OPEN = 2

        fun fromInt(value: Int) = InlineState(isSmall = value and NORMAL == 0, isMessageOpen = value and OPEN != 0)
    }
}

/** A voice recording. It is attached to a note, or to none ([NO_NOTE]). */
data class Recording(
    val id: Int,
    /** The note it belongs to, or [NO_NOTE]. */
    val noteId: Int,
    /** The sound file, in the app's private storage. */
    val file: File,
    val durationMs: Long,
    /** Epoch millis. */
    val createdAt: Long,
    /** Stays the same across backup and restore; it is what a note's text refers to. */
    val uuid: String = "",
    val inlineState: InlineState = InlineState(),
) {
    companion object {
        /**
         * The `noteId` of a recording that belongs to no note: one made from the
         * Recordings tab without picking a note. (Not 0, which stands for a note
         * that was not saved yet.)
         */
        const val NO_NOTE = -1
    }
}

/** The recordings of one note, or those of no note, for the list of all recordings. */
data class NoteRecordings(
    /** [Recording.NO_NOTE] for the recordings that belong to no note. */
    val noteId: Int,
    /** Empty for the recordings that belong to no note. */
    val noteTitle: String,
    /** Newest first; never empty. */
    val recordings: List<Recording>,
)

/** The recordings of each note: the list in the database and the sound files. */
interface RecordingRepository {
    /** Newest first. */
    fun observeRecordings(noteId: Int): Flow<List<Recording>>

    /** Every recording, newest first. */
    fun observeAllRecordings(): Flow<List<Recording>>

    /** A new, not yet existing file to record into. It becomes a recording with [add], or is dropped with [discard]. */
    fun newFile(): File

    /** Returns the new recording's uuid. */
    suspend fun add(noteId: Int, file: File, durationMs: Long): String

    suspend fun get(recordingId: Int): Recording?

    suspend fun setInlineState(recordingId: Int, state: InlineState)

    /** Deletes a file from [newFile] that did not become a recording. */
    fun discard(file: File)

    suspend fun delete(recordingId: Int)

    suspend fun deleteAllOf(noteId: Int)

    /**
     * Gives [toNoteId] its own copies of the recordings of [fromNoteId].
     * Returns the uuid of each copy by the uuid of its original.
     */
    suspend fun copyAll(fromNoteId: Int, toNoteId: Int): Map<String, String>
}
