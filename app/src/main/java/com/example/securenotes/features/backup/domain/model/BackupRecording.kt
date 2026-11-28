package com.example.securenotes.features.backup.domain.model

import java.io.File

/** What stands for "no note" where a recording says which note it belongs to. */
const val NO_NOTE_UUID = "no-note"

/**
 * A voice recording on the phone, as the backup sees it. It belongs to the
 * note [noteUuid], or to none ([NO_NOTE_UUID]).
 */
data class BackupRecording(
    val uuid: String,
    val noteUuid: String,
    /** Only used to name the file in Drive. */
    val noteTitle: String,
    val durationMs: Long,
    val createdAt: Long,
    /** The sound file. */
    val file: File,
)

/** A voice recording found in the Drive backup. */
data class RemoteRecording(
    val uuid: String,
    val noteUuid: String,
    val durationMs: Long,
    val createdAt: Long,
    val sizeBytes: Long,
)

/**
 * Which recordings a restore brings to the phone. A recording never changes
 * after it is made, so there is no "newer copy": it is either here or not.
 *
 * Rules, per recording in the backup:
 * - Already on the phone → nothing to do.
 * - Deleted on the phone since the last backup → not brought back; the next
 *   backup deletes it from Drive.
 * - Its note is not on the phone → skipped ([skipped]); there is nothing to attach it to.
 *   (A recording that belongs to no note is not skipped.)
 * - Otherwise → downloaded.
 */
data class RecordingRestorePlan(
    val toDownload: List<RemoteRecording>,
    val skipped: Int,
) {
    companion object {
        fun of(
            backup: List<RemoteRecording>,
            onPhone: Set<String>,
            deletedLocally: Set<String>,
            noteUuidsOnPhone: Set<String>,
        ): RecordingRestorePlan {
            val wanted = backup
                .distinctBy { it.uuid }
                .filter { it.uuid !in onPhone && it.uuid !in deletedLocally }
            val (withNote, withoutNote) =
                wanted.partition { it.noteUuid == NO_NOTE_UUID || it.noteUuid in noteUuidsOnPhone }
            return RecordingRestorePlan(toDownload = withNote, skipped = withoutNote.size)
        }
    }
}
