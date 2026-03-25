package com.example.securenotes.shared.ui.model

import com.example.securenotes.shared.domain.model.NoteModel
import com.example.securenotes.shared.utils.formatDate
import com.example.securenotes.shared.utils.formatDateTime

object UiNoteConverter {

    fun fromNoteModel(note: NoteModel): UiNote {
        return UiNote(
            id = note.id,
            title = note.title,
            content = note.content,
            lastModified = note.updatedAt,
            lastModifiedText = note.updatedAt.formatDateTime(),
            lastModifiedTextShort = note.updatedAt.formatDate(),
            isFavorite = note.isFavorite,
        )
    }
}
