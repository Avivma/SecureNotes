package com.example.securenotes.backup.auth

import android.content.Intent
import android.content.IntentSender
import com.example.securenotes.backup.model.BackupException
import com.example.securenotes.backup.model.DriveAccount
import kotlinx.coroutines.flow.StateFlow

/**
 * Connects a Google account and hands out Drive access tokens.
 *
 * Connecting may need the user: Google shows its account picker and consent
 * screen, which only an Activity can launch. So [connect] either finishes, or
 * returns [ConnectStep.NeedsUser]; the UI launches its intent sender and passes
 * the result to [finishConnect].
 *
 * Failures throw [BackupException].
 */
interface DriveAuthManager {

    /** The connected account, or `null`. Remembered across app restarts. */
    val account: StateFlow<DriveAccount?>

    suspend fun connect(): ConnectStep

    /** [resultData] is the Intent the consent screen returned (`null` if it was closed). */
    suspend fun finishConnect(resultData: Intent?): DriveAccount

    /**
     * A valid access token, without any UI. Throws [BackupException.Reason.NOT_CONNECTED]
     * if the user must connect again.
     */
    suspend fun accessToken(): String

    /** Revokes the app's Drive access (best effort) and forgets the account. Files in Drive are kept. */
    suspend fun disconnect()
}

sealed interface ConnectStep {
    data class Connected(val account: DriveAccount) : ConnectStep
    data class NeedsUser(val intentSender: IntentSender) : ConnectStep
}
