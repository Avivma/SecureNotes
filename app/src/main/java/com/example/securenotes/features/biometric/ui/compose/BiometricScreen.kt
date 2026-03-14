package com.example.securenotes.features.biometric.ui.compose

import androidx.activity.compose.BackHandler
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.securenotes.features.biometric.ui.BiometricViewModel
import com.example.securenotes.features.biometric.ui.state.BiometricEvent
import com.example.securenotes.features.biometric.ui.state.BiometricIntention
import com.example.securenotes.features.biometric.ui.state.BiometricState
import com.example.securenotes.navigation.Navigation
import com.example.securenotes.shared.ui.components.SimpleVerticalScreen
import com.example.securenotes.shared.ui.locals.LocalNavigationViewModel
import com.example.securenotes.shared.ui.messagehandler.ToastHandler
import kotlinx.coroutines.flow.collectLatest

@Composable
fun BiometricScreen(viewModel: BiometricViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context as FragmentActivity
    val lifecycleOwner = LocalLifecycleOwner.current
    val navigationViewModel = LocalNavigationViewModel.current

    fun buildAuthParams() = Triple(
        activity,
        ContextCompat.getMainExecutor(context),
        BiometricPrompt.PromptInfo.Builder()
            .setTitle("Fingerprint Authentication")
            .setSubtitle("Touch the sensor to authenticate")
            .setNegativeButtonText("Cancel")
            .build()
    )

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                viewModel.action(BiometricIntention.CancelAuthentication)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.action(BiometricIntention.AuthenticateUser(buildAuthParams()))
        viewModel.event.collectLatest { event ->
            when (event) {
                BiometricEvent.NavigateToMain -> navigationViewModel.navigateTo(Navigation.ToMain)
                BiometricEvent.ShowUnavailableMessage -> ToastHandler.toast(context, "Authentication unavailable")
            }
        }
    }

    BackHandler { activity.finish() }

    DisplayBiometricScreen(
        state = state,
        onRetry = { viewModel.action(BiometricIntention.AuthenticateUser(buildAuthParams())) }
    )
}

@Composable
private fun DisplayBiometricScreen(state: BiometricState, onRetry: () -> Unit) {
    SimpleVerticalScreen {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text = "Waiting for fingerprint...")

                if (state == BiometricState.DisplayFailedMessage) {
                    Spacer(modifier = Modifier.height(24.dp))
                    Button(onClick = onRetry) { Text("Retry") }
                }
            }
        }
    }
}

@Preview(showBackground = true, name = "Biometric – waiting")
@Composable
private fun DisplayBiometricWaitingPreview() {
    MaterialTheme {
        DisplayBiometricScreen(state = BiometricState.AskingForBiometric, onRetry = {})
    }
}

@Preview(showBackground = true, name = "Biometric – retry")
@Composable
private fun DisplayBiometricRetryPreview() {
    MaterialTheme {
        DisplayBiometricScreen(state = BiometricState.DisplayFailedMessage, onRetry = {})
    }
}
