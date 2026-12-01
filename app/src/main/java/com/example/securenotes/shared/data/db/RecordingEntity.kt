package com.example.securenotes.shared.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

/** A voice recording attached to a note. The sound itself is a file in the app's private storage. */
@Entity(
    tableName = RecordingEntity.TABLE_NAME,
    indices = [Index(value = ["noteId"]), Index(value = ["uuid"], unique = true)],
)
data class RecordingEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    /** Identifies the recording across installs and phones, like a note's uuid. */
    val uuid: String = UUID.randomUUID().toString(),
    /** The `notes.id` of the note it belongs to. */
    val noteId: Int,
    /** Name of the sound file inside the recordings folder. */
    val fileName: String,
    val durationMs: Long,
    val createdAt: Long = System.currentTimeMillis(),
    /** True until the recording was uploaded to the Drive backup. A recording never changes afterwards. */
    val needsBackup: Boolean = true,
    /**
     * How the recording is shown inside a note's text (`InlineState.toInt`):
     * small or normal, the message closed or open. 0 is small and closed. It is
     * how this phone shows it: not part of the backup.
     */
    val inlineState: Int = 0,
) {
    companion object {
        const val TABLE_NAME = "recordings"
    }
}
