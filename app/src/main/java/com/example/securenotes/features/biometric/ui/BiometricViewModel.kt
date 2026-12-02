package com.example.securenotes.features.biometric.ui

import android.app.Application
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.securenotes.features.applock.domain.Pattern
import com.example.securenotes.features.applock.domain.PatternLock
import com.example.securenotes.features.applock.domain.PatternTry
import com.example.securenotes.features.biometric.ui.state.BiometricEvent
import com.example.securenotes.features.biometric.ui.state.BiometricIntention
import com.example.securenotes.features.biometric.ui.state.BiometricState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.Executor
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

/**
 * The entrance to the app. The fingerprint is asked first. If a pattern was
 * set (inside the app, under "App lock"), it is the other way in: from the
 * fingerprint window's own button, from the screen, or by itself when the
 * phone has no usable fingerprint.
 */
@HiltViewModel
class BiometricViewModel @Inject constructor(
    private val application: Application,
    private val patternLock: PatternLock,
) : AndroidViewModel(application) {

    private var biometricPrompt: BiometricPrompt? = null
    private var wrongPatternJob: Job? = null

    private val _state = MutableStateFlow(BiometricState(hasPattern = patternLock.hasPattern))
    val state: StateFlow<BiometricState> = _state.asStateFlow()

    private val _event = MutableSharedFlow<BiometricEvent>(extraBufferCapacity = 1)
    val event: SharedFlow<BiometricEvent> = _event.asSharedFlow()

    fun action(intention: BiometricIntention) {
        when (intention) {
            is BiometricIntention.AuthenticateUser -> viewModelScope.launch {
                authenticateWithBiometrics(intention.authenticationParams)
            }
            BiometricIntention.CancelAuthentication -> cancelAuthentication()
            BiometricIntention.UsePattern -> showPattern()
            is BiometricIntention.PatternDrawn -> viewModelScope.launch { tryPattern(intention.pattern) }
            BiometricIntention.WaitOver -> _state.update { it.copy(waitUntil = patternLock.waitUntil) }
        }
    }

    private suspend fun authenticateWithBiometrics(
        authenticationParams: Triple<FragmentActivity, Executor, BiometricPrompt.PromptInfo>
    ) {
        val hasPattern = patternLock.hasPattern
        _state.update {
            it.copy(hasPattern = hasPattern, isPatternShown = false, isFingerprintFailed = false, isFingerprintUnavailable = false)
        }
        if (!isAuthenticationAvailable()) {
            _state.update { it.copy(isFingerprintUnavailable = true) }
            if (hasPattern) showPattern() else _event.emit(BiometricEvent.ShowUnavailableMessage)
            return
        }
        val (activity, executor, promptInfo) = authenticationParams
        when (authenticate(activity, executor, promptInfo)) {
            FingerprintResult.SUCCEEDED -> {
                // Getting in with the fingerprint forgets the wrong patterns.
                patternLock.reset()
                _event.emit(BiometricEvent.NavigateToMain)
            }
            // The window's own button, which says "Use pattern" when there is one.
            FingerprintResult.OTHER_WAY_ASKED ->
                if (hasPattern) showPattern() else _state.update { it.copy(isFingerprintFailed = true) }
            FingerprintResult.FAILED -> _state.update { it.copy(isFingerprintFailed = true) }
        }
    }

    private fun showPattern() {
        cancelAuthentication()
        _state.update {
            it.copy(
                hasPattern = patternLock.hasPattern,
                isPatternShown = patternLock.hasPattern,
                wrongPattern = null,
                triesLeft = null,
                isTooShort = false,
                waitUntil = patternLock.waitUntil,
            )
        }
    }

    private suspend fun tryPattern(pattern: Pattern) {
        wrongPatternJob?.cancel()
        when (val result = patternLock.tryPattern(pattern)) {
            PatternTry.Right -> _event.emit(BiometricEvent.NavigateToMain)
            PatternTry.TooShort -> showWrong(pattern) { it.copy(isTooShort = true, triesLeft = null) }
            is PatternTry.Wrong -> showWrong(pattern) { it.copy(isTooShort = false, triesLeft = result.triesLeft) }
            is PatternTry.MustWait ->
                _state.update { it.copy(wrongPattern = null, isTooShort = false, triesLeft = null, waitUntil = result.untilMs) }
        }
    }

    /** The wrong pattern stays on the grid, in red, for a moment. */
    private fun showWrong(pattern: Pattern, change: (BiometricState) -> BiometricState) {
        _state.update { change(it).copy(wrongPattern = pattern) }
        wrongPatternJob = viewModelScope.launch {
            delay(WRONG_SHOWN_MS)
            _state.update { it.copy(wrongPattern = null) }
        }
    }

    private suspend fun authenticate(
        activity: FragmentActivity,
        executor: Executor,
        promptInfo: BiometricPrompt.PromptInfo
    ): FingerprintResult = suspendCoroutine { continuation ->
        // The window can report an error more than once; only the first answer counts.
        var isAnswered = false
        fun answer(result: FingerprintResult) {
            if (isAnswered) return
            isAnswered = true
            continuation.resume(result)
        }
        biometricPrompt = BiometricPrompt(activity, executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    answer(FingerprintResult.SUCCEEDED)
                }
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    answer(
                        if (errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON) {
                            FingerprintResult.OTHER_WAY_ASKED
                        } else {
                            FingerprintResult.FAILED
                        }
                    )
                }
                override fun onAuthenticationFailed() {
                    // allow retry
                }
            })
        authenticateSafe(promptInfo)
    }

    fun authenticateSafe(info: BiometricPrompt.PromptInfo) {
        Handler(Looper.getMainLooper()).post {
            try {
                biometricPrompt?.authenticate(info)
            } catch (e: IllegalStateException) {
                Log.e("BiometricAuth", "Biometric prompt failed: ${e.message}")
            }
        }
    }

    private fun isAuthenticationAvailable(): Boolean {
        val biometricManager = BiometricManager.from(application)
        return biometricManager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) ==
                BiometricManager.BIOMETRIC_SUCCESS
    }

    private fun cancelAuthentication() {
        biometricPrompt?.cancelAuthentication()
        biometricPrompt = null
    }

    private enum class FingerprintResult { SUCCEEDED, OTHER_WAY_ASKED, FAILED }

    private companion object {
        const val WRONG_SHOWN_MS = 900L
    }
}
