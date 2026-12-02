package com.example.securenotes.features.biometric.ui.compose

import androidx.activity.compose.BackHandler
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.securenotes.R
import com.example.securenotes.features.applock.domain.Pattern
import com.example.securenotes.features.applock.ui.LockButton
import com.example.securenotes.features.applock.ui.LockTextButton
import com.example.securenotes.features.applock.ui.PatternGrid
import com.example.securenotes.features.biometric.ui.BiometricViewModel
import com.example.securenotes.features.biometric.ui.state.BiometricEvent
import com.example.securenotes.features.biometric.ui.state.BiometricIntention
import com.example.securenotes.features.biometric.ui.state.BiometricState
import com.example.securenotes.navigation.Navigation
import com.example.securenotes.shared.ui.locals.LocalNavigationViewModel
import com.example.securenotes.shared.ui.messagehandler.ToastHandler
import com.example.securenotes.shared.ui.theme.Nocturne
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import java.util.Locale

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
            // The window's one button is the way to the pattern, when there is one.
            .setNegativeButtonText(if (viewModel.state.value.hasPattern) "Use pattern" else "Cancel")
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
        onUseFingerprint = { viewModel.action(BiometricIntention.AuthenticateUser(buildAuthParams())) },
        onUsePattern = { viewModel.action(BiometricIntention.UsePattern) },
        onPatternDrawn = { viewModel.action(BiometricIntention.PatternDrawn(it)) },
        onWaitOver = { viewModel.action(BiometricIntention.WaitOver) },
    )
}

/**
 * The entrance. With the fingerprint: the lock, a line of text, "Use
 * fingerprint" and, when a pattern was set, "Use pattern". With the pattern:
 * the grid, what went wrong beneath the title, and the way back to the
 * fingerprint at the bottom.
 */
@Composable
private fun DisplayBiometricScreen(
    state: BiometricState,
    onUseFingerprint: () -> Unit,
    onUsePattern: () -> Unit,
    onPatternDrawn: (Pattern) -> Unit,
    onWaitOver: () -> Unit,
) {
    val waitLeftMs = waitLeftMs(state.waitUntil, onWaitOver)
    val isWaiting = state.isPatternShown && waitLeftMs > 0
    val isWrong = state.isPatternShown && state.wrongPattern != null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Nocturne.surface)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            LockBadge(
                when {
                    isWrong -> Nocturne.error
                    isWaiting -> Nocturne.onSurfaceVariant
                    else -> Nocturne.primary
                },
            )
            when {
                !state.isPatternShown -> Headline(
                    title = "SecureNotes is locked",
                    line = when {
                        state.isFingerprintUnavailable -> "The fingerprint cannot be used right now"
                        state.isFingerprintFailed -> "The fingerprint was not read"
                        else -> "Touch the fingerprint sensor"
                    },
                )
                isWaiting -> Headline("Too many tries", "Try the pattern again in ${waitLeftMs.asCountdown()}")
                state.isTooShort && isWrong -> Headline("Draw your pattern", "Connect at least 4 dots", Nocturne.error)
                state.triesLeft != null -> Headline(
                    title = "Wrong pattern",
                    line = if (state.triesLeft == 1) "1 try left" else "${state.triesLeft} tries left",
                    lineColor = Nocturne.error,
                )
                else -> Headline("Draw your pattern", "")
            }
            if (state.isPatternShown) {
                PatternGrid(
                    onDrawn = onPatternDrawn,
                    color = if (isWrong) Nocturne.error else Nocturne.primary,
                    isEnabled = !isWaiting,
                    shown = state.wrongPattern,
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when {
                // While the pattern waits, the fingerprint is the way in, so it is the main button.
                isWaiting && !state.isFingerprintUnavailable ->
                    LockButton("Use fingerprint", painterResource(R.drawable.ic_fingerprint), onUseFingerprint)
                state.isPatternShown -> if (!state.isFingerprintUnavailable) {
                    LockTextButton("Use fingerprint instead", painterResource(R.drawable.ic_fingerprint), onUseFingerprint)
                }
                else -> {
                    LockButton("Use fingerprint", painterResource(R.drawable.ic_fingerprint), onUseFingerprint)
                    if (state.hasPattern) {
                        LockButton("Use pattern", painterResource(R.drawable.ic_pattern), onUsePattern, isMain = false)
                    }
                }
            }
        }
    }
}

/** Millis left until [waitUntil], counted down once a second; [onOver] is called when it reaches zero. */
@Composable
private fun waitLeftMs(waitUntil: Long?, onOver: () -> Unit): Long {
    var left by remember(waitUntil) {
        mutableLongStateOf(((waitUntil ?: 0L) - System.currentTimeMillis()).coerceAtLeast(0L))
    }
    val currentOnOver by rememberUpdatedState(onOver)
    LaunchedEffect(waitUntil) {
        if (waitUntil == null) return@LaunchedEffect
        while (true) {
            left = (waitUntil - System.currentTimeMillis()).coerceAtLeast(0L)
            if (left == 0L) break
            delay(250)
        }
        currentOnOver()
    }
    return left
}

@Composable
private fun LockBadge(color: Color) {
    Box(
        modifier = Modifier
            .size(72.dp)
            .background(Nocturne.surfaceContainer, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Default.Lock, contentDescription = null, tint = color, modifier = Modifier.size(32.dp))
    }
}

@Composable
private fun Headline(title: String, line: String, lineColor: Color = Nocturne.onSurfaceVariant) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, color = Nocturne.onSurface, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        // Keeps its height when empty, so the grid does not jump when a message appears.
        Text(
            line,
            color = lineColor,
            fontSize = 15.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.heightIn(min = 22.dp),
        )
    }
}

/** Minutes and seconds left, rounded up, for example "0:27". */
private fun Long.asCountdown(): String {
    val seconds = (this + 999) / 1000
    return "%d:%02d".format(Locale.ENGLISH, seconds / 60, seconds % 60)
}

@Preview(showBackground = true, name = "Entrance – fingerprint")
@Composable
private fun EntranceFingerprintPreview() {
    DisplayBiometricScreen(BiometricState(hasPattern = true), {}, {}, {}, {})
}

@Preview(showBackground = true, name = "Entrance – wrong pattern")
@Composable
private fun EntranceWrongPatternPreview() {
    DisplayBiometricScreen(
        BiometricState(hasPattern = true, isPatternShown = true, wrongPattern = listOf(0, 1, 4, 7), triesLeft = 3),
        {}, {}, {}, {},
    )
}

@Preview(showBackground = true, name = "Entrance – wait")
@Composable
private fun EntranceWaitPreview() {
    DisplayBiometricScreen(
        BiometricState(hasPattern = true, isPatternShown = true, waitUntil = Long.MAX_VALUE),
        {}, {}, {}, {},
    )
}
