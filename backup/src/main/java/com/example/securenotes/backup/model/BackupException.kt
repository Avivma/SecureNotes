package com.example.securenotes.backup.model

/** Every failure of the :backup module, with a [reason] the app can react to. */
class BackupException(
    val reason: Reason,
    message: String,
    cause: Throwable? = null,
    /** The HTTP status when Google Drive answered with an error. */
    val httpCode: Int? = null,
) : Exception(message, cause) {

    enum class Reason {
        /** No account connected, or access was revoked: the user must connect again. */
        NOT_CONNECTED,

        /** The user finished Google's consent screen without allowing access to Drive. */
        ACCESS_NOT_GRANTED,

        /** The user closed the Google account or consent screen. */
        CANCELLED,

        /** No internet, or Google could not be reached. */
        NETWORK,

        /** Restore found no backup folder in the connected Drive. */
        NO_BACKUP,

        /** The Google Drive storage is full. */
        STORAGE_FULL,

        /** Anything else (Google Play services missing, misconfigured OAuth client, ...). */
        UNKNOWN,
    }
}
