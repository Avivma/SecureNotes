package com.example.securenotes.shared.ui.model

import com.example.securenotes.shared.domain.model.NoteModel
import com.example.securenotes.shared.utils.formatHumanFriendly

object UiNoteConverter {

    fun fromNoteModel(note: NoteModel): UiNote {
        return UiNote(
            id = note.id,
            title = note.title,
            content = note.content,
            lastModified = note.updatedAt,
            lastModifiedText = note.updatedAt.formatHumanFriendly(),
            lastModifiedTextShort = note.updatedAt.formatHumanFriendly(),
            isFavorite = note.isFavorite,
        )
    }
}
