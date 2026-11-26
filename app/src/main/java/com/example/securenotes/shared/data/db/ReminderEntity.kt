package com.example.securenotes.shared.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

/** A reminder: a short text the phone shows as a notification at a chosen time. Not tied to a note. */
@Entity(
    tableName = ReminderEntity.TABLE_NAME,
    indices = [Index(value = ["uuid"], unique = true)],
)
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    /** Identifies the reminder across installs and phones (the Drive backup matches by it). */
    val uuid: String = UUID.randomUUID().toString(),
    val text: String,
    /** When to remind, epoch millis. */
    val remindAt: Long,
    val createdAt: Long = System.currentTimeMillis(),
    val lastModified: Long = System.currentTimeMillis(),
    /** True once its notification was shown, so it is not shown a second time. */
    val isNotified: Boolean = false,
    /** True when the reminder changed since the last Drive backup. */
    val needsBackup: Boolean = true,
) {
    companion object {
        const val TABLE_NAME = "reminders"
    }
}
