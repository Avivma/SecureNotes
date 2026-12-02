package com.example.securenotes.features.biometric.ui.state

import com.example.securenotes.features.applock.domain.Pattern

/** The entrance: the fingerprint is asked first; a pattern, if one was set, is the other way in. */
data class BiometricState(
    /** A pattern was set, so "Use pattern" is offered. */
    val hasPattern: Boolean = false,
    /** The pattern grid is shown instead of the fingerprint. */
    val isPatternShown: Boolean = false,
    /** The fingerprint window closed without letting the user in. */
    val isFingerprintFailed: Boolean = false,
    /** The phone has no fingerprint that can be used right now. */
    val isFingerprintUnavailable: Boolean = false,
    /** The wrong pattern that was just drawn, shown in red for a moment. */
    val wrongPattern: Pattern? = null,
    /** Tries left before the pattern has to wait; `null` until a wrong one was drawn. */
    val triesLeft: Int? = null,
    /** The last pattern had too few dots (it was not counted). */
    val isTooShort: Boolean = false,
    /** Too many wrong tries: the pattern is not accepted until this time (epoch millis). */
    val waitUntil: Long? = null,
)
