package com.example.securenotes.features.biometric.ui.state

import androidx.biometric.BiometricPrompt
import androidx.fragment.app.FragmentActivity
import com.example.securenotes.features.applock.domain.Pattern
import java.util.concurrent.Executor

sealed class BiometricIntention {
    data class AuthenticateUser(val authenticationParams: Triple<FragmentActivity, Executor, BiometricPrompt.PromptInfo>) : BiometricIntention()
    object CancelAuthentication : BiometricIntention()
    /** Show the pattern grid instead of the fingerprint. */
    object UsePattern : BiometricIntention()
    /** The finger was lifted from the grid. */
    data class PatternDrawn(val pattern: Pattern) : BiometricIntention()
    /** The wait after too many wrong patterns may be over. */
    object WaitOver : BiometricIntention()
}
