package com.example.securenotes.shared.domain.model

data class NoteModel (
    val id: Int = 0,
    val title: String,
    /**
     * Plain text representation of the note's content. Used everywhere outside
     * the modify-note editor for previews, search highlighting, and display.
     * Mirrors the `notes.plainContent` column.
     */
    val content: String,
    /**
     * Raw JSON-encoded `RichContent` from the `notes.content` column. Carries
     * formatting metadata (spans). Only the modify-note feature parses this;
     * other features ignore it.
     */
    val richContentJson: String = "",
    val updatedAt: Long,
    val creationTime: Long,
    val isFavorite: Boolean = false,
)