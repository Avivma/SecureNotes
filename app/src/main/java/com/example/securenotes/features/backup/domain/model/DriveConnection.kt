package com.example.securenotes.features.backup.domain.model

import android.content.IntentSender

/** Result of starting to connect Google Drive. */
sealed interface ConnectOutcome {
    data class Connected(val email: String) : ConnectOutcome

    /** Google must show its account picker / consent screen; the UI launches [intentSender]. */
    data class NeedsUserConsent(val intentSender: IntentSender) : ConnectOutcome
}

/** Why a Drive operation failed, in terms the screen can explain. */
enum class DriveFailure {
    NOT_CONNECTED,
    ACCESS_NOT_GRANTED,
    CANCELLED,
    NETWORK,
    STORAGE_FULL,
    NO_BACKUP_FOUND,
    UNKNOWN,
}

class DriveFailureException(val failure: DriveFailure, cause: Throwable? = null) :
    Exception(failure.name, cause)
