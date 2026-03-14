package com.example.securenotes.features.biometric.ui.state

sealed class BiometricState {
    object AskingForBiometric : BiometricState()
    object DisplayFailedMessage : BiometricState()
}
