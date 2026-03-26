package com.example.securenotes.shared.search.domain.model

data class SearchDialogNoteModel (
    val id: Int,
    val title: String,
    val content: String,
    val updatedAt: Long,
    val isFavorite: Boolean,
)