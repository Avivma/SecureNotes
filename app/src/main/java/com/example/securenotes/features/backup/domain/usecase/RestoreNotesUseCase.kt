package com.example.securenotes.features.backup.domain.usecase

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
 * "Restore": reads every note from the Drive folder and merges it into the
 * notes on the phone, following the rules of [RestorePlan].
 *
 * Everything is downloaded first and then applied in one database transaction,
 * so a restore that fails half way changes nothing.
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

        val plan = RestorePlan.of(local.allNotes(), backup, local.deletedNoteUuids())
        if (plan.changesCount > 0) local.applyRestore(plan.toInsert, plan.toUpdate)
        return RestoreResult(
            added = plan.toInsert.size,
            updated = plan.toUpdate.size,
            keptLocal = plan.keptLocal,
            unreadable = downloaded.unreadable,
        )
    }
}
