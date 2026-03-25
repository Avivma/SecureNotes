package com.example.securenotes.shared.ui.model

data class UiNote(
    val id: Int,
    val title: String,
    val content: String,
    val lastModified: Long,
    val lastModifiedText: String,
    val lastModifiedTextShort: String,
    val isFavorite: Boolean = false,
)
