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
    /** The last failure, kept on screen until the next action. */
    val errorMessage: String? = null,
    /** True right after connecting when Drive already holds a backup this install never made. */
    val isRestoreOffered: Boolean = false,
    /**
     * Set while asking whether to upload recordings over mobile data: how many
     * bytes of recordings are waiting.
     */
    val mobileDataQuestionBytes: Long? = null,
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

    /** The user agreed to upload the waiting recordings over mobile data. */
    data object BackUpOnMobileData : BackupIntention()
    data object DismissMobileDataQuestion : BackupIntention()

    data object Restore : BackupIntention()

    data object DismissRestoreOffer : BackupIntention()
}

sealed class BackupEvent {
    data class LaunchConsent(val intentSender: IntentSender) : BackupEvent()
    data class ShowMessage(val message: String) : BackupEvent()
}
