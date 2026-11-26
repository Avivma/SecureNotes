package com.example.securenotes.features.backup.domain.usecase

import com.example.securenotes.features.backup.domain.model.DriveFailure
import com.example.securenotes.features.backup.domain.model.DriveFailureException
import com.example.securenotes.features.backup.domain.model.RecordingRestorePlan
import com.example.securenotes.features.backup.domain.model.RestorePlan
import com.example.securenotes.features.backup.domain.model.RestoreResult
import com.example.securenotes.features.backup.domain.repository.LocalBackupStore
import com.example.securenotes.features.backup.domain.repository.RemoteBackupStore
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * True when it makes sense to offer a restore right after connecting: this
 * install never backed up, and the Drive folder already holds a backup (a new
 * phone, or the app was reinstalled).
 */
class ShouldOfferRestoreUseCase @Inject constructor(private val remote: RemoteBackupStore) {
    suspend operator fun invoke(): Boolean =
        remote.observeDestination().first().lastBackupAt == null && remote.hasBackup()
}

/**
 * "Restore": reads every note and reminder from the Drive folder and merges
 * them into what is on the phone, following the rules of [RestorePlan].
 *
 * Notes and reminders are downloaded first and then applied in one database
 * transaction, so a restore that fails there changes nothing.
 *
 * Recordings come after, one by one, following [RecordingRestorePlan]: each
 * needs its note to be on the phone already. If they stop half way, what
 * arrived stays, and the next restore continues with the rest.
 */
class RestoreNotesUseCase @Inject constructor(
    private val local: LocalBackupStore,
    private val remote: RemoteBackupStore,
) {
    suspend operator fun invoke(onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }): RestoreResult {
        val downloaded = remote.download(onProgress)
        // Two files for one note should not happen; if they do, the later edit counts.
        val backup = downloaded.notes
            .groupBy { it.uuid }
            .map { (_, copies) -> copies.maxBy { it.lastModified } }

        val backupReminders = downloaded.reminders
            .groupBy { it.uuid }
            .map { (_, copies) -> copies.maxBy { it.lastModified } }

        val plan = RestorePlan.of(
            local = local.allNotes(),
            backup = backup,
            deletedLocally = local.deletedNoteUuids(),
            localReminders = local.allReminders(),
            backupReminders = backupReminders,
        )
        if (plan.changesCount > 0) local.applyRestore(plan)

        val recordingPlan = RecordingRestorePlan.of(
            backup = remote.listRecordings(),
            onPhone = local.recordingUuids(),
            deletedLocally = local.deletedNoteUuids(),
            noteUuidsOnPhone = local.allNotes().map { it.uuid }.toSet(),
        )
        var recordingsAdded = 0
        var recordingsFailed = 0
        var stoppedBy: DriveFailure? = null
        for ((index, recording) in recordingPlan.toDownload.withIndex()) {
            val file = local.newRecordingDownloadFile()
            try {
                remote.downloadRecording(recording, file)
                if (local.addRestoredRecording(recording, file)) recordingsAdded++ else recordingsFailed++
            } catch (e: DriveFailureException) {
                file.delete()
                // A problem that would repeat for every recording ends the downloads.
                if (e.failure != DriveFailure.UNKNOWN) {
                    stoppedBy = e.failure
                    break
                }
                recordingsFailed++
            }
            onProgress(index + 1, recordingPlan.toDownload.size)
        }

        return RestoreResult(
            added = plan.toInsert.size + plan.remindersToInsert.size,
            updated = plan.toUpdate.size + plan.remindersToUpdate.size,
            keptLocal = plan.keptLocal,
            unreadable = downloaded.unreadable,
            recordingsAdded = recordingsAdded,
            recordingsSkipped = recordingPlan.skipped,
            recordingsFailed = recordingsFailed,
            stoppedBy = stoppedBy,
        )
    }
}
