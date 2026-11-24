package com.example.securenotes.shared.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.securenotes.shared.utils.SPKeys
import java.util.UUID

@Entity(
    tableName = SPKeys.NOTE_TABLE_NAME,
    indices = [Index(value = ["uuid"], unique = true)],
)
data class NoteEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val title: String,
    val content: String,
    val plainContent: String = "",
    val lastModified: Long = System.currentTimeMillis(),

    // SHOULD NOT BE MODIFIED
    val createdAt: Long = System.currentTimeMillis(),

    val sortOrder: Int = 0,
    val isFavorite: Boolean = false,
    val lastOpenedAt: Long = 0L,

    /**
     * Identifies the note across installs and phones (the Drive backup matches
     * notes by it). [id] is auto-increment and only means something on one phone.
     */
    val uuid: String = UUID.randomUUID().toString(),

    /** True when the note changed since the last Drive backup. */
    val needsBackup: Boolean = true,
)
