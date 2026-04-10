package com.example.securenotes.features.modifynote.domain.model

import com.example.securenotes.shared.data.richtext.RichContent

/**
 * Domain model used inside the modify-note feature. Carries the [RichContent]
 * (text + spans) instead of a raw plain string. The repository converts to/from
 * the shared [com.example.securenotes.shared.domain.model.NoteModel] at the
 * boundary, parsing/encoding JSON via [com.example.securenotes.shared.data.richtext.RichContentJson].
 */
data class ModifyNoteModel(
    val id: Int,
    val title: String,
    val content: RichContent,
    val updatedAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis()
)
