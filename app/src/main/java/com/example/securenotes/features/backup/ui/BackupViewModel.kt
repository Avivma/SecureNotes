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
import com.example.securenotes.features.backup.domain.usecase.ConnectDriveUseCase
import com.example.securenotes.features.backup.domain.usecase.DisconnectDriveUseCase
import com.example.securenotes.features.backup.domain.usecase.FinishConnectDriveUseCase
import com.example.securenotes.features.backup.domain.usecase.ObserveBackupDestinationUseCase
import com.example.securenotes.features.backup.domain.usecase.ObserveDriveAccountUseCase
import com.example.securenotes.features.backup.domain.usecase.ObservePendingBackupChangesUseCase
import com.example.securenotes.features.backup.domain.usecase.RenameBackupFolderUseCase
import com.example.securenotes.features.backup.domain.usecase.RestoreNotesUseCase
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
    private val restoreNotes: RestoreNotesUseCase,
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
            BackupIntention.BackUpNow -> transfer(isRestore = false) { onProgress -> messageFor(backupNotes(onProgress)) }
            BackupIntention.Restore -> transfer(isRestore = true) { onProgress -> messageFor(restoreNotes(onProgress)) }
        }
    }

    private suspend fun connect() {
        when (val outcome = connectDrive()) {
            is ConnectOutcome.Connected -> showMessage("Connected as ${outcome.email}")
            is ConnectOutcome.NeedsUserConsent -> _event.emit(BackupEvent.LaunchConsent(outcome.intentSender))
        }
    }

    private suspend fun finishConnect(data: Intent?) {
        val email = finishConnectDrive(data)
        showMessage("Connected as $email")
    }

    /** Runs a backup or restore with the progress bar on; [run] returns the message to show at the end. */
    private fun transfer(isRestore: Boolean, run: suspend (onProgress: (Int, Int) -> Unit) -> String) {
        if (_state.value.isBusy || _state.value.isTransferring) return
        _state.update { it.copy(transfer = TransferProgress(isRestore)) }
        viewModelScope.launch {
            try {
                val message = run { done, total ->
                    _state.update { it.copy(transfer = TransferProgress(isRestore, done, total)) }
                }
                showMessage(message)
            } catch (e: DriveFailureException) {
                L.e("$TAG - ${if (isRestore) "restore" else "backup"} ${e.failure}", e.cause)
                showMessage(messageFor(e.failure, e))
            } finally {
                _state.update { it.copy(transfer = null) }
            }
        }
    }

    /** Runs [block] with the busy indicator on, and reports failures as messages. */
    private fun runBusy(block: suspend () -> Unit) {
        if (_state.value.isBusy || _state.value.isTransferring) return
        _state.update { it.copy(isBusy = true) }
        viewModelScope.launch {
            try {
                block()
            } catch (e: DriveFailureException) {
                L.e("$TAG - ${e.failure}", e.cause)
                showMessage(messageFor(e.failure, e))
            } finally {
                _state.update { it.copy(isBusy = false) }
            }
        }
    }

    private suspend fun showMessage(message: String) = _event.emit(BackupEvent.ShowMessage(message))

    private fun messageFor(result: BackupResult): String {
        val done = listOfNotNull(
            result.uploaded.takeIf { it > 0 }?.let { "$it uploaded" },
            result.deleted.takeIf { it > 0 }?.let { "$it removed" },
        ).joinToString(", ")
        return when {
            result.nothingToDo -> "Everything is already backed up"
            result.isComplete -> "Backup finished: $done"
            result.stoppedBy != null ->
                "Backup stopped: ${messageFor(result.stoppedBy, null)}" + if (done.isEmpty()) "" else " ($done so far)"
            else -> "Backup finished, but ${result.failed} notes failed. Try again."
        }
    }

    private fun messageFor(result: RestoreResult): String {
        val done = listOfNotNull(
            result.added.takeIf { it > 0 }?.let { "$it added" },
            result.updated.takeIf { it > 0 }?.let { "$it updated" },
        ).joinToString(", ")
        val unreadable = if (result.unreadable > 0) " (${result.unreadable} files could not be read)" else ""
        return if (result.nothingChanged) {
            "Nothing to restore: your notes are already up to date$unreadable"
        } else {
            "Restore finished: $done$unreadable"
        }
    }

    private fun messageFor(failure: DriveFailure, e: DriveFailureException?): String = when (failure) {
        DriveFailure.CANCELLED -> "Connection cancelled"
        DriveFailure.NETWORK -> "No internet connection. Try again."
        DriveFailure.NOT_CONNECTED -> "Google Drive access was removed. Connect again."
        DriveFailure.STORAGE_FULL -> "Your Google Drive storage is full."
        DriveFailure.NO_BACKUP_FOUND -> "No backup folder \"${_state.value.folderName}\" was found in your Drive."
        // Shown with Google's detail: it names setup problems such as a wrong SHA-1.
        DriveFailure.UNKNOWN -> "Google Drive error" + (e?.cause?.message?.let { ": $it" } ?: "")
    }

    private companion object {
        const val TAG = "BackupViewModel"
    }
}
