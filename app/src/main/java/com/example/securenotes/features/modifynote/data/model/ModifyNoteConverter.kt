package com.example.securenotes.features.modifynote.data.model

import com.example.securenotes.features.modifynote.domain.model.ModifyNoteModel
import com.example.securenotes.shared.data.richtext.FoldToken
import com.example.securenotes.shared.data.richtext.RecordingToken
import com.example.securenotes.shared.data.richtext.RichContentJson
import com.example.securenotes.shared.domain.model.NoteModel

object ModifyNoteConverter {
    /**
     * Modify-note → shared `NoteModel`.
     *
     * Encodes [ModifyNoteModel.content] as JSON for the `richContentJson`
     * carrier and exposes the plain text as `content` so other features
     * (home/recent/search) keep working unchanged.
     */
    fun noteToCommon(note: ModifyNoteModel): NoteModel {
        return NoteModel(
            id = note.id,
            title = note.title,
            content = FoldToken.toPlain(RecordingToken.toPlain(note.content.text)),
            richContentJson = RichContentJson.encode(note.content),
            updatedAt = note.updatedAt,
            creationTime = note.createdAt
        )
    }

    /**
     * Shared `NoteModel` → modify-note.
     *
     * Parses [NoteModel.richContentJson] back into a `RichContent`. If parsing
     * fails (legacy plain-text notes from before the migration, or empty
     * notes) falls back to a `RichContent` wrapping the plain text. The next
     * save will rewrite the row as proper JSON.
     */
    fun commonToNote(noteModel: NoteModel): ModifyNoteModel {
        val rich = if (noteModel.richContentJson.isNotEmpty()) {
            RichContentJson.decodeOrWrapPlain(noteModel.richContentJson)
        } else {
            // Brand new note or row never written with richContentJson set.
            com.example.securenotes.shared.data.richtext.RichContent(text = noteModel.content)
        }
        return ModifyNoteModel(
            id = noteModel.id,
            title = noteModel.title,
            content = rich,
            updatedAt = noteModel.updatedAt,
            createdAt = noteModel.creationTime
        )
    }
}
