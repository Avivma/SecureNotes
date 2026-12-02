package com.example.securenotes.features.biometric.utils

import java.util.concurrent.TimeUnit

object AppStateTracker {
    var lastBackgroundTimestamp: Long? = null

    /** The app's screen was already made once since the process began; `false` in a process that just started. */
    var hasStartedInThisProcess = false

    /** Until this time (epoch millis) coming back to the app does not ask for the fingerprint. */
    private var noLockUntil = 0L

    /**
     * The app is about to open another app's screen for a result (Google's consent
     * screen). Locking on return would replace the screen that waits for the result,
     * and the result would be lost. The pause is short and ends with the result.
     */
    fun pauseLockForExternalScreen() {
        noLockUntil = System.currentTimeMillis() + TimeUnit.MINUTES.toMillis(EXTERNAL_SCREEN_MINUTES)
    }

    fun resumeLock() {
        noLockUntil = 0L
    }

    val isLockPaused: Boolean get() = System.currentTimeMillis() < noLockUntil

    private const val EXTERNAL_SCREEN_MINUTES = 5L
}
