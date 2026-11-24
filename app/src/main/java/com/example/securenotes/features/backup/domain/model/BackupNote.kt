package com.example.securenotes.features.backup.domain.model

/** Everything needed to bring a note back exactly as it was. Matched by [uuid]. */
data class BackupNote(
    val uuid: String,
    val title: String,
    /** Rich-content JSON, or plain text for old notes (the `notes.content` column). */
    val content: String,
    val plainContent: String,
    val lastModified: Long,
    val createdAt: Long,
    val isFavorite: Boolean,
    val sortOrder: Int,
    val lastOpenedAt: Long,
)
