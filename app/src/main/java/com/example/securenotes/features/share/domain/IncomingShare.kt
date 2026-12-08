package com.example.securenotes.features.share.domain

import com.example.securenotes.features.recordings.domain.RecordingRepository
import com.example.securenotes.shared.data.richtext.RichContent
import com.example.securenotes.shared.data.richtext.RichContentJson
import com.example.securenotes.shared.domain.model.NoteModel
import com.example.securenotes.shared.domain.repository.NoteRepository
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** What another app shared with this app: a text, a sound file, or both. */
data class IncomingShare(
    val subject: String = "",
    val text: String = "",
    /** A copy of the shared sound in the app's own storage; it is deleted once it became a recording. */
    val audio: File? = null,
    /** The sound file's name in the app it came from, if that app told it. */
    val audioName: String = "",
    val audioDurationMs: Long = 0L,
)

/**
 * Holds what was shared until the app is unlocked: a share never opens the app
 * past the fingerprint or the pattern. One at a time; a newer one replaces it.
 */
@Singleton
class IncomingShares @Inject constructor() {
    private var waiting: IncomingShare? = null

    @Synchronized
    fun put(share: IncomingShare) {
        waiting?.audio?.takeIf { it != share.audio }?.delete()
        waiting = share
    }

    /** The waiting share, which is then no longer waiting. */
    @Synchronized
    fun take(): IncomingShare? = waiting.also { waiting = null }
}

/**
 * Saves what was shared as a new note: the text is the note's text, a sound
 * file becomes a recording of the note. Returns the new note's id.
 */
class SaveIncomingShareUseCase @Inject constructor(
    private val noteRepository: NoteRepository,
    private val recordingRepository: RecordingRepository,
) {
    @Throws(IOException::class)
    suspend operator fun invoke(share: IncomingShare, now: Long = System.currentTimeMillis()): Int {
        // The sound first: if it cannot be kept, no half-made note is left behind.
        val recordingFile = share.audio?.let { audio ->
            val file = recordingRepository.newFile()
            try {
                audio.copyTo(file, overwrite = true)
            } catch (e: IOException) {
                recordingRepository.discard(file)
                throw e
            } finally {
                audio.delete()
            }
            file
        }
        val noteId = noteRepository.insertNote(
            NoteModel(
                title = titleOf(share),
                content = share.text,
                richContentJson = RichContentJson.encode(RichContent(text = share.text)),
                updatedAt = now,
                creationTime = now,
            ),
        ).toInt()
        if (recordingFile != null) recordingRepository.add(noteId, recordingFile, share.audioDurationMs)
        return noteId
    }

    companion object {
        const val RECORDING_TITLE = "Shared recording"
        private const val MAX_TITLE = 80

        /**
         * The subject if the other app gave one. A sound without a subject is
         * named after its file. A text without a subject stays untitled.
         */
        fun titleOf(share: IncomingShare): String {
            val subject = share.subject.lineSequence().firstOrNull().orEmpty().trim()
            if (subject.isNotEmpty()) return subject.take(MAX_TITLE)
            if (share.audio == null) return ""
            return share.audioName.substringBeforeLast('.').trim().take(MAX_TITLE).ifEmpty { RECORDING_TITLE }
        }
    }
}
