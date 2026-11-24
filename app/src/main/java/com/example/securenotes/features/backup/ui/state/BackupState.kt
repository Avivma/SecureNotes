package com.example.securenotes.features.backup.ui.state

import android.content.Intent
import android.content.IntentSender

data class BackupState(
    /** `null` while not connected. */
    val connectedEmail: String? = null,
    /** True while connecting, disconnecting or renaming the folder. */
    val isBusy: Boolean = false,
    val folderName: String = "",
    /** Epoch millis of the last finished backup, or `null` if there was none. */
    val lastBackupAt: Long? = null,
    /** Notes changed or deleted since the last backup. */
    val pendingChanges: Int = 0,
    /** Set while a backup or a restore runs. */
    val transfer: TransferProgress? = null,
) {
    val isTransferring: Boolean get() = transfer != null
}

/** [total] is 0 until the number of notes to move is known. */
data class TransferProgress(val isRestore: Boolean, val done: Int = 0, val total: Int = 0)

sealed class BackupIntention {
    data object Connect : BackupIntention()

    /** The result of Google's consent screen launched for [BackupEvent.LaunchConsent]. */
    data class ConsentFinished(val data: Intent?) : BackupIntention()

    data object Disconnect : BackupIntention()

    data class RenameFolder(val name: String) : BackupIntention()

    data object BackUpNow : BackupIntention()

    data object Restore : BackupIntention()
}

sealed class BackupEvent {
    data class LaunchConsent(val intentSender: IntentSender) : BackupEvent()
    data class ShowMessage(val message: String) : BackupEvent()
}
