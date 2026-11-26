package com.example.securenotes.features.backup.domain.model

/** A reminder as the backup carries it. Matched by [uuid], like a note. */
data class BackupReminder(
    val uuid: String,
    val text: String,
    /** When to remind, epoch millis. */
    val remindAt: Long,
    val createdAt: Long,
    val lastModified: Long,
)
