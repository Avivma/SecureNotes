package com.example.securenotes.features.backup.domain.model

/** Where the backup goes and when it last finished. */
data class BackupDestination(
    val folderName: String,
    /** Epoch millis, or `null` if no backup finished yet. */
    val lastBackupAt: Long?,
)

/**
 * What Drive did with a batch of notes and reminders, by uuid. [failed] are
 * single items that could not be processed; [stoppedBy] is a problem that ended
 * the batch early.
 */
data class RemoteBatch(
    val succeeded: Set<String>,
    val failed: Set<String>,
    val stoppedBy: DriveFailure?,
)

/** What was read from Drive. [unreadable] files were skipped (download failed or content corrupt). */
data class RemoteNotes(
    val notes: List<BackupNote>,
    val unreadable: Int,
    val reminders: List<BackupReminder> = emptyList(),
)

/** Outcome of one "Restore". [added] and [updated] cover notes and reminders together. */
data class RestoreResult(
    val added: Int,
    val updated: Int,
    /** Notes whose copy on the phone is the same or newer, so they were left as they are. */
    val keptLocal: Int,
    val unreadable: Int,
    val recordingsAdded: Int = 0,
    /** Recordings left in Drive because their note is not on the phone. */
    val recordingsSkipped: Int = 0,
    val recordingsFailed: Int = 0,
    /** Set when downloading recordings ended early; notes and reminders were already restored. */
    val stoppedBy: DriveFailure? = null,
) {
    val nothingChanged: Boolean get() = added == 0 && updated == 0 && recordingsAdded == 0
}

/** Outcome of one "Back up now". The counts cover notes, reminders and recordings together. */
data class BackupResult(
    val uploaded: Int,
    val deleted: Int,
    val failed: Int,
    /** Set when the backup ended early; what succeeded before it is kept. */
    val stoppedBy: DriveFailure?,
) {
    val isComplete: Boolean get() = failed == 0 && stoppedBy == null
    val nothingToDo: Boolean get() = isComplete && uploaded == 0 && deleted == 0
}
