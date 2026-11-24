package com.example.securenotes.features.backup.domain.usecase

import android.content.Intent
import com.example.securenotes.features.backup.domain.model.ConnectOutcome
import com.example.securenotes.features.backup.domain.repository.DriveAccountRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ObserveDriveAccountUseCase @Inject constructor(private val repo: DriveAccountRepository) {
    operator fun invoke(): Flow<String?> = repo.observeConnectedEmail()
}

class ConnectDriveUseCase @Inject constructor(private val repo: DriveAccountRepository) {
    suspend operator fun invoke(): ConnectOutcome = repo.connect()
}

class FinishConnectDriveUseCase @Inject constructor(private val repo: DriveAccountRepository) {
    suspend operator fun invoke(consentResult: Intent?): String = repo.finishConnect(consentResult)
}

class DisconnectDriveUseCase @Inject constructor(private val repo: DriveAccountRepository) {
    suspend operator fun invoke() = repo.disconnect()
}
