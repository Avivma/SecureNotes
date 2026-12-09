package com.example.securenotes.shared.share

import android.content.Context
import android.content.Intent
import com.example.securenotes.shared.data.richtext.FoldToken
import com.example.securenotes.shared.data.richtext.RecordingToken
import com.example.securenotes.shared.data.richtext.RichContentJson
import com.example.securenotes.shared.domain.repository.NoteRepository
import javax.inject.Inject

/** A note as it is handed to another app: plain text only. */
data class NoteShare(
    /** The note's title; apps that have a subject line (mail) use it. */
    val subject: String,
    /** The title, an empty line, and the note's text. */
    val text: String,
) {
    companion object {
        /**
         * The note as plain text. List lines keep their `- ` and `1. ` at the start,
         * which are part of the text. Styling (bold, colors, headings) is not text
         * and stays behind, and so do the lines that hold a voice recording.
         *
         * @param text the note's text as the editor holds it.
         * @return `null` if there is nothing to share.
         */
        fun of(title: String, text: String): NoteShare? {
            // A folded part goes out as its short line followed by its full text.
            val body = FoldToken.toPlain(text).lineSequence()
                .filterNot { RecordingToken.isLine(it, 0, it.length) }
                .joinToString("\n")
                .trim()
            val subject = title.trim()
            val whole = listOf(subject, body).filter { it.isNotEmpty() }.joinToString("\n\n")
            return if (whole.isEmpty()) null else NoteShare(subject, whole)
        }
    }
}

/** A saved note as plain text for another app; `null` if the note is gone or empty. */
class GetNoteShareUseCase @Inject constructor(private val noteRepository: NoteRepository) {
    suspend operator fun invoke(noteId: Int): NoteShare? {
        val note = noteRepository.getNote(noteId) ?: return null
        val text = if (note.richContentJson.isEmpty()) note.content else RichContentJson.decodeOrWrapPlain(note.richContentJson).text
        return NoteShare.of(note.title, text)
    }
}

/** Opens Android's list of apps the note can be sent to. */
fun Context.send(share: NoteShare) {
    val intent = Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .putExtra(Intent.EXTRA_TEXT, share.text)
    if (share.subject.isNotEmpty()) intent.putExtra(Intent.EXTRA_SUBJECT, share.subject)
    startActivity(Intent.createChooser(intent, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

const val NOTHING_TO_SHARE = "This note is empty"
