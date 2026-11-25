package com.example.securenotes.backup.auth

import android.accounts.Account
import android.content.Context
import android.content.Intent
import com.example.securenotes.backup.model.BackupException
import com.example.securenotes.backup.model.BackupException.Reason
import com.example.securenotes.backup.model.DriveAccount
import com.example.securenotes.backup.store.BackupPrefs
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * [DriveAuthManager] on Google Identity's Authorization API. Google matches
 * this app to its OAuth client by package name and signing SHA-1, so no client
 * id or secret is needed here.
 */
class GoogleDriveAuthManager(
    context: Context,
    private val prefs: BackupPrefs,
) : DriveAuthManager {

    private val appContext = context.applicationContext
    private val client = Identity.getAuthorizationClient(appContext)

    private val _account = MutableStateFlow(prefs.accountEmail?.let(::DriveAccount))
    override val account: StateFlow<DriveAccount?> = _account.asStateFlow()

    override suspend fun connect(): ConnectStep {
        val result = authorize(forEmail = null)
        consentStep(result)?.let { return it }
        return try {
            ConnectStep.Connected(remember(result))
        } catch (e: BackupException) {
            // Google Play services handed out a token Google no longer accepts
            // (access was removed since). Drop it and ask once more.
            if (e.httpCode != HTTP_UNAUTHORIZED) throw e
            forgetCachedToken(result.accessToken)
            val fresh = authorize(forEmail = null)
            consentStep(fresh) ?: ConnectStep.Connected(remember(fresh))
        }
    }

    private fun consentStep(result: AuthorizationResult): ConnectStep? {
        val pendingIntent = result.pendingIntent
        return if (result.hasResolution() && pendingIntent != null) {
            ConnectStep.NeedsUser(pendingIntent.intentSender)
        } else {
            null
        }
    }

    override suspend fun finishConnect(resultData: Intent?): DriveAccount {
        if (resultData == null) throw BackupException(Reason.CANCELLED, "Connection cancelled")
        val result = try {
            client.getAuthorizationResultFromIntent(resultData)
        } catch (e: ApiException) {
            throw e.toBackupException()
        }
        // On Google's screen the Drive permission is a box the user has to tick.
        if (DRIVE_SCOPE !in result.grantedScopes) {
            forgetCachedToken(result.accessToken)
            throw BackupException(Reason.ACCESS_NOT_GRANTED, "Access to Google Drive was not allowed")
        }
        return remember(result)
    }

    override suspend fun accessToken(): String {
        val email = prefs.accountEmail ?: throw notConnected()
        val result = authorize(forEmail = email)
        if (result.hasResolution()) throw notConnected()
        return result.accessToken ?: throw notConnected()
    }

    override suspend fun disconnect() {
        val token = runCatching { accessToken() }.getOrNull()
        prefs.clear()
        _account.value = null
        // Without revoking, connecting again would silently reuse the old grant.
        if (token != null) {
            runCatching { revoke(token) }
            // Play services keeps handing out the revoked token until it is told to drop it.
            forgetCachedToken(token)
        }
    }

    /** Makes Google Play services drop [token] from its cache, so the next request gets a new one. */
    private suspend fun forgetCachedToken(token: String?) {
        if (token == null) return
        withContext(Dispatchers.IO) { runCatching { GoogleAuthUtil.clearToken(appContext, token) } }
    }

    private suspend fun authorize(forEmail: String?): AuthorizationResult {
        val request = AuthorizationRequest.builder()
            .setRequestedScopes(SCOPES)
            .apply { if (forEmail != null) setAccount(Account(forEmail, GOOGLE_ACCOUNT_TYPE)) }
            .build()
        return try {
            client.authorize(request).await()
        } catch (e: ApiException) {
            throw e.toBackupException()
        }
    }

    private suspend fun remember(result: AuthorizationResult): DriveAccount {
        val signIn = result.toGoogleSignInAccount()
        // The result often carries no account details, so ask Google who the token belongs to.
        val email = signIn?.email ?: signIn?.account?.name ?: result.accessToken?.let { fetchEmail(it) }
            ?: throw BackupException(Reason.UNKNOWN, "Google did not say which account was connected")
        prefs.accountEmail = email
        return DriveAccount(email).also { _account.value = it }
    }

    private suspend fun fetchEmail(token: String): String? = withContext(Dispatchers.IO) {
        val connection = URL(USER_INFO_URL).openConnection() as HttpURLConnection
        try {
            connection.setRequestProperty("Authorization", "Bearer " + token)
            if (connection.responseCode !in 200..299) {
                val code = connection.responseCode
                throw BackupException(Reason.UNKNOWN, "Reading the account email failed: $code", httpCode = code)
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            JSONObject(body).optString("email").takeIf { it.isNotBlank() }
        } catch (e: IOException) {
            throw BackupException(Reason.NETWORK, "Could not reach Google", e)
        } finally {
            connection.disconnect()
        }
    }

    /** Revoking the token revokes the whole grant, so the next connect asks again. */
    private suspend fun revoke(token: String) = withContext(Dispatchers.IO) {
        val connection = URL(REVOKE_URL).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            val body = "token=" + URLEncoder.encode(token, "UTF-8")
            connection.outputStream.use { it.write(body.toByteArray()) }
            if (connection.responseCode !in 200..299) throw IOException("Revoke failed: " + connection.responseCode)
        } finally {
            connection.disconnect()
        }
    }

    private fun notConnected() = BackupException(Reason.NOT_CONNECTED, "Google Drive is not connected")

    private fun ApiException.toBackupException(): BackupException {
        val reason = when (statusCode) {
            CommonStatusCodes.CANCELED -> Reason.CANCELLED
            CommonStatusCodes.NETWORK_ERROR, CommonStatusCodes.TIMEOUT -> Reason.NETWORK
            CommonStatusCodes.SIGN_IN_REQUIRED -> Reason.NOT_CONNECTED
            else -> Reason.UNKNOWN
        }
        return BackupException(reason, "Google authorization failed (code $statusCode): $message", this)
    }

    private companion object {
        /** `drive.file`: only files this app created. `email`: to show which account is connected. */
        const val DRIVE_SCOPE = "https://www.googleapis.com/auth/drive.file"
        val SCOPES = listOf(Scope(DRIVE_SCOPE), Scope("email"))
        const val HTTP_UNAUTHORIZED = 401
        const val GOOGLE_ACCOUNT_TYPE = "com.google"
        const val USER_INFO_URL = "https://www.googleapis.com/oauth2/v3/userinfo"
        const val REVOKE_URL = "https://oauth2.googleapis.com/revoke"
    }
}
