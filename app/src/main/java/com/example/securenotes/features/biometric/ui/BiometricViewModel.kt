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
import com.example.securenotes.features.biometric.ui.state.BiometricEvent
import com.example.securenotes.features.biometric.ui.state.BiometricIntention
import com.example.securenotes.features.biometric.ui.state.BiometricState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.Executor
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

@HiltViewModel
class BiometricViewModel @Inject constructor(
    private val application: Application
) : AndroidViewModel(application) {

    private var biometricPrompt: BiometricPrompt? = null

    private val _state = MutableStateFlow<BiometricState>(BiometricState.AskingForBiometric)
    val state: StateFlow<BiometricState> = _state.asStateFlow()

    private val _event = MutableSharedFlow<BiometricEvent>(extraBufferCapacity = 1)
    val event: SharedFlow<BiometricEvent> = _event.asSharedFlow()

    fun action(intention: BiometricIntention) {
        when (intention) {
            is BiometricIntention.AuthenticateUser -> viewModelScope.launch {
                authenticateWithBiometrics(intention.authenticationParams)
            }
            BiometricIntention.CancelAuthentication -> cancelAuthentication()
        }
    }

    private suspend fun authenticateWithBiometrics(
        authenticationParams: Triple<FragmentActivity, Executor, BiometricPrompt.PromptInfo>
    ) {
        _state.value = BiometricState.AskingForBiometric
        if (!isAuthenticationAvailable()) {
            _event.emit(BiometricEvent.ShowUnavailableMessage)
            return
        }
        val (activity, executor, promptInfo) = authenticationParams
        val succeeded = hasAuthenticate(activity, executor, promptInfo)
        if (succeeded) {
            _event.emit(BiometricEvent.NavigateToMain)
        } else {
            _state.value = BiometricState.DisplayFailedMessage
        }
    }

    private suspend fun hasAuthenticate(
        activity: FragmentActivity,
        executor: Executor,
        promptInfo: BiometricPrompt.PromptInfo
    ): Boolean = suspendCoroutine { continuation ->
        biometricPrompt = BiometricPrompt(activity, executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    continuation.resume(true)
                }
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    continuation.resume(false)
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
}
