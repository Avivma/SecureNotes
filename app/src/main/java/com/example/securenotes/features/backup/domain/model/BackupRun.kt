package com.example.securenotes.features.backup.domain.model

/** Where the backup goes and when it last finished. */
data class BackupDestination(
    val folderName: String,
    /** Epoch millis, or `null` if no backup finished yet. */
    val lastBackupAt: Long?,
)

/**
 * What Drive did with a batch of notes. [failed] are single notes that could
 * not be processed; [stoppedBy] is a problem that ended the batch early.
 */
data class RemoteBatch(
    val succeeded: Set<String>,
    val failed: Set<String>,
    val stoppedBy: DriveFailure?,
)

/** The notes read from Drive. [unreadable] files were skipped (download failed or content corrupt). */
data class RemoteNotes(
    val notes: List<BackupNote>,
    val unreadable: Int,
)

/** Outcome of one "Restore". */
data class RestoreResult(
    val added: Int,
    val updated: Int,
    /** Notes whose copy on the phone is the same or newer, so they were left as they are. */
    val keptLocal: Int,
    val unreadable: Int,
) {
    val nothingChanged: Boolean get() = added == 0 && updated == 0
}

/** Outcome of one "Back up now". */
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
