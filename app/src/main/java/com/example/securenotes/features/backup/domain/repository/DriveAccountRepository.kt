package com.example.securenotes.features.backup.domain.repository

import android.content.Intent
import com.example.securenotes.features.backup.domain.model.ConnectOutcome
import kotlinx.coroutines.flow.Flow

/** The Google account used for backups. Failures throw `DriveFailureException`. */
interface DriveAccountRepository {
    /** The connected account's email, or `null` when not connected. */
    fun observeConnectedEmail(): Flow<String?>
    suspend fun connect(): ConnectOutcome
    suspend fun finishConnect(consentResult: Intent?): String
    suspend fun disconnect()
}
