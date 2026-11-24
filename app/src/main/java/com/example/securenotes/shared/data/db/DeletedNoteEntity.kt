package com.example.securenotes.shared.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A note deleted since the last Drive backup. The note row itself is gone, so
 * this is what tells the next backup to delete the note's file from Drive.
 */
@Entity(tableName = DeletedNoteEntity.TABLE_NAME)
data class DeletedNoteEntity(
    @PrimaryKey
    val uuid: String,
    val deletedAt: Long = System.currentTimeMillis(),
) {
    companion object {
        const val TABLE_NAME = "deleted_notes"
    }
}
