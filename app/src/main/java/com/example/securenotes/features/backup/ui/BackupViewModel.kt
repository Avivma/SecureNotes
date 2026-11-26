package com.example.securenotes.features.backup.ui

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.securenotes.core.utils.L
import com.example.securenotes.features.backup.domain.model.BackupResult
import com.example.securenotes.features.backup.domain.model.ConnectOutcome
import com.example.securenotes.features.backup.domain.model.DriveFailure
import com.example.securenotes.features.backup.domain.model.DriveFailureException
import com.example.securenotes.features.backup.domain.model.RestoreResult
import com.example.securenotes.features.backup.domain.usecase.BackupNotesUseCase
import com.example.securenotes.features.backup.domain.usecase.RecordingsWaitingOnMobileDataUseCase
import com.example.securenotes.features.backup.domain.usecase.ConnectDriveUseCase
import com.example.securenotes.features.backup.domain.usecase.DisconnectDriveUseCase
import com.example.securenotes.features.backup.domain.usecase.FinishConnectDriveUseCase
import com.example.securenotes.features.backup.domain.usecase.ObserveBackupDestinationUseCase
import com.example.securenotes.features.backup.domain.usecase.ObserveDriveAccountUseCase
import com.example.securenotes.features.backup.domain.usecase.ObservePendingBackupChangesUseCase
import com.example.securenotes.features.backup.domain.usecase.RenameBackupFolderUseCase
import com.example.securenotes.features.backup.domain.usecase.RestoreNotesUseCase
import com.example.securenotes.features.backup.domain.usecase.ShouldOfferRestoreUseCase
import com.example.securenotes.features.reminder.domain.RescheduleRemindersUseCase
import com.example.securenotes.features.backup.ui.state.BackupEvent
import com.example.securenotes.features.backup.ui.state.BackupIntention
import com.example.securenotes.features.backup.ui.state.BackupState
import com.example.securenotes.features.backup.ui.state.TransferProgress
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Everything here is launched on the main dispatcher: the use cases move their
 * own blocking work (network, database) off it.
 */
@HiltViewModel
class BackupViewModel @Inject constructor(
    observeDriveAccount: ObserveDriveAccountUseCase,
    observeBackupDestination: ObserveBackupDestinationUseCase,
    observePendingChanges: ObservePendingBackupChangesUseCase,
    private val connectDrive: ConnectDriveUseCase,
    private val finishConnectDrive: FinishConnectDriveUseCase,
    private val disconnectDrive: DisconnectDriveUseCase,
    private val renameBackupFolder: RenameBackupFolderUseCase,
    private val backupNotes: BackupNotesUseCase,
    private val recordingsWaitingOnMobileData: RecordingsWaitingOnMobileDataUseCase,
    private val restoreNotes: RestoreNotesUseCase,
    private val shouldOfferRestore: ShouldOfferRestoreUseCase,
    private val rescheduleReminders: RescheduleRemindersUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow(BackupState())
    val state: StateFlow<BackupState> = _state.asStateFlow()

    private val _event = MutableSharedFlow<BackupEvent>(extraBufferCapacity = 1)
    val event: SharedFlow<BackupEvent> = _event.asSharedFlow()

    init {
        viewModelScope.launch {
            observeDriveAccount().collect { email -> _state.update { it.copy(connectedEmail = email) } }
        }
        viewModelScope.launch {
            observeBackupDestination().collect { destination ->
                _state.update { it.copy(folderName = destination.folderName, lastBackupAt = destination.lastBackupAt) }
            }
        }
        viewModelScope.launch {
            observePendingChanges().collect { count -> _state.update { it.copy(pendingChanges = count) } }
        }
    }

    fun action(intention: BackupIntention) {
        when (intention) {
            BackupIntention.Connect -> runBusy { connect() }
            is BackupIntention.ConsentFinished -> runBusy { finishConnect(intention.data) }
            BackupIntention.Disconnect -> runBusy {
                disconnectDrive()
                showMessage("Google Drive disconnected")
            }
            is BackupIntention.RenameFolder -> runBusy { renameBackupFolder(intention.name) }
            BackupIntention.BackUpNow -> askOrBackUp()
            BackupIntention.BackUpOnMobileData -> {
                _state.update { it.copy(mobileDataQuestionBytes = null) }
                backUp()
            }
            BackupIntention.DismissMobileDataQuestion -> _state.update { it.copy(mobileDataQuestionBytes = null) }
            BackupIntention.Restore -> transfer(isRestore = true) { onProgress ->
                val result = restoreNotes(onProgress)
                // The backup may hold reminders that this phone never scheduled.
                rescheduleReminders()
                messageFor(result)
            }
            BackupIntention.DismissRestoreOffer -> _state.update { it.copy(isRestoreOffered = false) }
        }
    }

    /** Large recordings are not sent over mobile data without asking. */
    private fun askOrBackUp() {
        if (_state.value.isBusy || _state.value.isTransferring) return
        viewModelScope.launch {
            val waiting = recordingsWaitingOnMobileData()
            if (waiting == null) backUp() else _state.update { it.copy(mobileDataQuestionBytes = waiting) }
        }
    }

    private fun backUp() = transfer(isRestore = false) { onProgress -> messageFor(backupNotes(onProgress)) }

    private suspend fun connect() {
        when (val outcome = connectDrive()) {
            is ConnectOutcome.Connected -> onConnected(outcome.email)
            is ConnectOutcome.NeedsUserConsent -> _event.emit(BackupEvent.LaunchConsent(outcome.intentSender))
        }
    }

    private suspend fun finishConnect(data: Intent?) {
        onConnected(finishConnectDrive(data))
    }

    private suspend fun onConnected(email: String) {
        showMessage("Connected as $email")
        // A failed check only means no offer; the Restore button is still there.
        val offer = try {
            shouldOfferRestore()
        } catch (e: DriveFailureException) {
            L.e("$TAG - restore offer check ${e.failure}", e.cause)
            false
        }
        if (offer) _state.update { it.copy(isRestoreOffered = true) }
    }

    /** Runs a backup or restore with the progress bar on; [run] returns the message to show at the end. */
    private fun transfer(isRestore: Boolean, run: suspend (onProgress: (Int, Int) -> Unit) -> String) {
        if (_state.value.isBusy || _state.value.isTransferring) return
        _state.update { it.copy(transfer = TransferProgress(isRestore), errorMessage = null, isRestoreOffered = false) }
        viewModelScope.launch {
            try {
                val message = run { done, total ->
                    _state.update { it.copy(transfer = TransferProgress(isRestore, done, total)) }
                }
                showMessage(message)
            } catch (e: DriveFailureException) {
                L.e("$TAG - ${if (isRestore) "restore" else "backup"} ${e.failure}", e.cause)
                showError(messageFor(e.failure, e))
            } finally {
                _state.update { it.copy(transfer = null) }
            }
        }
    }

    /** Runs [block] with the busy indicator on, and reports failures as messages. */
    private fun runBusy(block: suspend () -> Unit) {
        if (_state.value.isBusy || _state.value.isTransferring) return
        _state.update { it.copy(isBusy = true, errorMessage = null) }
        viewModelScope.launch {
            try {
                block()
            } catch (e: DriveFailureException) {
                L.e("$TAG - ${e.failure}", e.cause)
                // Closing Google's consent screen is the user's choice, not an error to keep on screen.
                if (e.failure == DriveFailure.CANCELLED) showMessage(messageFor(e.failure, e)) else showError(messageFor(e.failure, e))
            } finally {
                _state.update { it.copy(isBusy = false) }
            }
        }
    }

    private suspend fun showMessage(message: String) = _event.emit(BackupEvent.ShowMessage(message))

    /** Failures stay on the screen: a toast is too short for "why" and is gone before it is read. */
    private fun showError(message: String) = _state.update { it.copy(errorMessage = message) }

    private fun messageFor(result: BackupResult): String {
        val done = listOfNotNull(
            result.uploaded.takeIf { it > 0 }?.let { "$it uploaded" },
            result.deleted.takeIf { it > 0 }?.let { "$it removed" },
        ).joinToString(", ")
        return when {
            result.nothingToDo -> "Everything is already backed up"
            result.isComplete -> "Backup finished: $done"
            result.stoppedBy != null -> {
                showError("Backup stopped: ${messageFor(result.stoppedBy, null)}")
                if (done.isEmpty()) "Backup stopped" else "Backup stopped ($done so far)"
            }
            else -> {
                showError("${result.failed} items could not be backed up. Tap Back up now to try again.")
                "Backup finished with problems"
            }
        }
    }

    private fun messageFor(result: RestoreResult): String {
        val done = listOfNotNull(
            result.added.takeIf { it > 0 }?.let { "$it added" },
            result.updated.takeIf { it > 0 }?.let { "$it updated" },
            result.recordingsAdded.takeIf { it > 0 }?.let { "$it recordings added" },
        ).joinToString(", ")
        val unreadable = if (result.unreadable > 0) " (${result.unreadable} files could not be read)" else ""
        val problems = listOfNotNull(
            result.stoppedBy?.let { "Downloading recordings stopped: ${messageFor(it, null)}" },
            result.recordingsFailed.takeIf { it > 0 }
                ?.let { "$it recordings could not be downloaded. Tap Restore from Drive to try again." },
            result.recordingsSkipped.takeIf { it > 0 }
                ?.let { "$it recordings were left in Drive: their note is not on this phone." },
        )
        if (problems.isNotEmpty()) showError(problems.joinToString("\n"))
        return if (result.nothingChanged) {
            "Nothing to restore: everything is already up to date$unreadable"
        } else {
            "Restore finished: $done$unreadable"
        }
    }

    private fun messageFor(failure: DriveFailure, e: DriveFailureException?): String = when (failure) {
        DriveFailure.CANCELLED -> "Connection cancelled"
        DriveFailure.NETWORK -> "No internet connection. Try again."
        DriveFailure.NOT_CONNECTED -> "Google Drive access was removed. Connect again."
        DriveFailure.ACCESS_NOT_GRANTED ->
            "Google Drive access was not allowed. Connect again and tick the Google Drive box on Google's screen."
        DriveFailure.STORAGE_FULL -> "Your Google Drive storage is full."
        DriveFailure.NO_BACKUP_FOUND -> "No backup folder \"${_state.value.folderName}\" was found in your Drive."
        // Shown with Google's detail: it names setup problems such as a wrong SHA-1.
        DriveFailure.UNKNOWN -> "Google Drive error" + (e?.cause?.message?.let { ": $it" } ?: "")
    }

    private companion object {
        const val TAG = "BackupViewModel"
    }
}
