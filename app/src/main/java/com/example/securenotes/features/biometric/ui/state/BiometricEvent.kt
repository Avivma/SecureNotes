package com.example.securenotes.features.biometric.ui.state

sealed class BiometricEvent {
    object NavigateToMain : BiometricEvent()
    object ShowUnavailableMessage : BiometricEvent()
}
