package com.example.securenotes.features.backup.data.remote

import android.content.Intent
import com.example.securenotes.backup.auth.ConnectStep
import com.example.securenotes.backup.auth.DriveAuthManager
import com.example.securenotes.backup.model.BackupException
import com.example.securenotes.backup.service.DriveBackupService
import com.example.securenotes.features.backup.domain.model.ConnectOutcome
import com.example.securenotes.features.backup.domain.model.DriveFailure
import com.example.securenotes.features.backup.domain.model.DriveFailureException
import com.example.securenotes.features.backup.domain.repository.DriveAccountRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/** Adapts the :backup module's [DriveAuthManager] to the backup feature's domain. */
class DriveAccountRepositoryImp @Inject constructor(
    private val auth: DriveAuthManager,
    private val backupService: DriveBackupService,
) : DriveAccountRepository {

    override fun observeConnectedEmail(): Flow<String?> = auth.account.map { it?.email }

    override suspend fun connect(): ConnectOutcome = translatingFailures {
        when (val step = auth.connect()) {
            is ConnectStep.Connected -> ConnectOutcome.Connected(step.account.email)
            is ConnectStep.NeedsUser -> ConnectOutcome.NeedsUserConsent(step.intentSender)
        }
    }

    override suspend fun finishConnect(consentResult: Intent?): String =
        translatingFailures { auth.finishConnect(consentResult).email }

    override suspend fun disconnect() = translatingFailures {
        auth.disconnect()
        // The folder and last-backup time belonged to that account.
        backupService.refreshStatus()
    }
}

/** Turns the module's [BackupException] into the domain's [DriveFailureException]. */
internal inline fun <T> translatingFailures(block: () -> T): T = try {
    block()
} catch (e: BackupException) {
    throw DriveFailureException(e.toDriveFailure(), e)
}

internal fun BackupException.toDriveFailure(): DriveFailure = when (reason) {
    BackupException.Reason.NOT_CONNECTED -> DriveFailure.NOT_CONNECTED
    BackupException.Reason.ACCESS_NOT_GRANTED -> DriveFailure.ACCESS_NOT_GRANTED
    BackupException.Reason.CANCELLED -> DriveFailure.CANCELLED
    BackupException.Reason.NETWORK -> DriveFailure.NETWORK
    BackupException.Reason.STORAGE_FULL -> DriveFailure.STORAGE_FULL
    BackupException.Reason.NO_BACKUP -> DriveFailure.NO_BACKUP_FOUND
    BackupException.Reason.UNKNOWN -> DriveFailure.UNKNOWN
}
