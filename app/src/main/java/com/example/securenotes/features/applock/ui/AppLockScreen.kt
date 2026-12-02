package com.example.securenotes.features.applock.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.securenotes.features.applock.domain.Pattern
import com.example.securenotes.navigation.Navigation
import com.example.securenotes.shared.ui.locals.LocalNavigationViewModel
import com.example.securenotes.shared.ui.theme.Nocturne

/**
 * "App lock", inside the app: the fingerprint, which is always asked, and the
 * pattern, which can be set, changed and removed here. A new pattern is drawn
 * twice. The old one is not asked for: whoever is here already got in, and a
 * forgotten pattern has to be replaceable.
 */
@Composable
fun AppLockScreen(viewModel: AppLockViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val navigationViewModel = LocalNavigationViewModel.current
    val goBack = {
        if (state.step != SetStep.NONE) viewModel.cancelSetting() else navigationViewModel.navigateTo(Navigation.Back)
        Unit
    }
    BackHandler(enabled = state.step != SetStep.NONE, onBack = goBack)

    AppLockContent(
        state = state,
        onBack = goBack,
        onSet = viewModel::startSetting,
        onRemove = viewModel::remove,
        onDrawn = viewModel::drawn,
        onStartOver = viewModel::startSetting,
    )
}

@Composable
private fun AppLockContent(
    state: AppLockUiState,
    onBack: () -> Unit,
    onSet: () -> Unit,
    onRemove: () -> Unit,
    onDrawn: (Pattern) -> Unit,
    onStartOver: () -> Unit,
) {
    var isAskingToRemove by remember { mutableStateOf(false) }
    if (isAskingToRemove) {
        AlertDialog(
            onDismissRequest = { isAskingToRemove = false },
            containerColor = Nocturne.surfaceContainerHigh,
            title = { Text("Remove the pattern?", color = Nocturne.onSurface) },
            text = { Text("Only the fingerprint will open the app.", color = Nocturne.onSurfaceVariant) },
            confirmButton = {
                TextButton(onClick = {
                    isAskingToRemove = false
                    onRemove()
                }) { Text("Remove", color = Nocturne.error) }
            },
            dismissButton = {
                TextButton(onClick = { isAskingToRemove = false }) { Text("Cancel", color = Nocturne.primary) }
            },
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Nocturne.surface)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Nocturne.primary)
            }
            Text(
                "App lock",
                color = Nocturne.onSurface,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 4.dp),
            )
        }

        if (state.step == SetStep.NONE) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SettingRow("Fingerprint", "Asked every time the app opens") {
                    Text("Always on", color = Nocturne.onSurfaceVariant, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 12.dp))
                }
                SettingRow(
                    name = "Pattern",
                    about = if (state.hasPattern) "For when the fingerprint does not work" else "Another way in, for when the fingerprint does not work",
                ) {
                    if (state.hasPattern) {
                        TextButton(onClick = onSet) { Text("Change", color = Nocturne.primary) }
                        TextButton(onClick = { isAskingToRemove = true }) { Text("Remove", color = Nocturne.error) }
                    } else {
                        TextButton(onClick = onSet) { Text("Set", color = Nocturne.primary) }
                    }
                }
                Text(
                    "After 5 wrong patterns the pattern waits 30 seconds, then longer each time. The fingerprint always works.",
                    color = Nocturne.onSurfaceVariant,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                )
                if (state.isJustSaved) {
                    Text(
                        "The pattern was saved.",
                        color = Nocturne.tertiary,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                }
            }
        } else {
            val isSecond = state.step == SetStep.DRAW_AGAIN
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StepBar(isOn = true)
                    StepBar(isOn = isSecond)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        if (isSecond) "Draw it again" else "Draw a pattern",
                        color = Nocturne.onSurface,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = state.problem ?: if (isSecond) "The same pattern, to make sure" else "Connect at least 4 dots",
                        color = if (state.problem != null) Nocturne.error else Nocturne.onSurfaceVariant,
                        fontSize = 15.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.heightIn(min = 22.dp),
                    )
                }
                PatternGrid(onDrawn = onDrawn, color = Nocturne.tertiary)
            }
            Box(Modifier.padding(horizontal = 24.dp, vertical = 28.dp)) {
                // Kept in place on the first step too, so the grid does not move between the steps.
                if (isSecond) LockTextButton("Start over", icon = null, onClick = onStartOver) else Box(Modifier.height(48.dp))
            }
        }
    }
}

@Composable
private fun StepBar(isOn: Boolean) {
    Box(
        Modifier
            .width(28.dp)
            .height(4.dp)
            .background(if (isOn) Nocturne.primary else Nocturne.outlineVariant, RoundedCornerShape(2.dp)),
    )
}

@Composable
private fun SettingRow(name: String, about: String, action: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Nocturne.surfaceContainerHigh, RoundedCornerShape(16.dp))
            .padding(start = 16.dp, end = 4.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(name, color = Nocturne.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Text(about, color = Nocturne.onSurfaceVariant, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
        }
        action()
    }
}

/** A wide, rounded button of the entrance and of this screen. [isMain] is the filled one. */
@Composable
fun LockButton(text: String, icon: Painter, onClick: () -> Unit, isMain: Boolean = true) {
    val content = if (isMain) Nocturne.onPrimaryFixed else Nocturne.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(50))
            .background(if (isMain) Nocturne.primary else Nocturne.surfaceContainerHighest)
            .clickable(role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(22.dp))
        Text(text, color = content, fontSize = 16.sp, fontWeight = FontWeight.Medium)
    }
}

/** The quiet button under a grid: text only, on the screen's background. */
@Composable
fun LockTextButton(text: String, icon: Painter?, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(50))
            .clickable(role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = Nocturne.primary, modifier = Modifier.size(20.dp))
        Text(text, color = Nocturne.primary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

@Preview(showBackground = true, name = "App lock")
@Composable
private fun AppLockPreview() {
    AppLockContent(AppLockUiState(hasPattern = true), {}, {}, {}, {}, {})
}

@Preview(showBackground = true, name = "App lock – draw again")
@Composable
private fun AppLockDrawAgainPreview() {
    AppLockContent(AppLockUiState(step = SetStep.DRAW_AGAIN), {}, {}, {}, {}, {})
}
