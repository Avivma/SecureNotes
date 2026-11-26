package com.example.securenotes.features.backup.ui.screen

import androidx.activity.compose.rememberLauncherForActivityResult
import com.example.securenotes.features.biometric.utils.AppStateTracker
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.securenotes.R
import com.example.securenotes.features.backup.ui.BackupViewModel
import com.example.securenotes.features.backup.ui.state.BackupEvent
import com.example.securenotes.features.backup.ui.state.BackupIntention
import com.example.securenotes.features.backup.ui.state.BackupState
import com.example.securenotes.features.backup.ui.state.TransferProgress
import com.example.securenotes.navigation.Navigation
import com.example.securenotes.shared.ui.locals.LocalNavigationViewModel
import com.example.securenotes.shared.ui.messagehandler.ToastHandler
import com.example.securenotes.shared.ui.theme.Nocturne
import kotlinx.coroutines.flow.collectLatest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BackupScreen(viewModel: BackupViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val navigationViewModel = LocalNavigationViewModel.current

    // Google's account picker / consent screen is an Activity of Play services.
    val consentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        AppStateTracker.resumeLock()
        viewModel.action(BackupIntention.ConsentFinished(result.data))
    }

    LaunchedEffect(Unit) {
        viewModel.event.collectLatest { event ->
            when (event) {
                is BackupEvent.LaunchConsent -> {
                    // Reading Google's screens can take longer than the lock timeout.
                    AppStateTracker.pauseLockForExternalScreen()
                    consentLauncher.launch(IntentSenderRequest.Builder(event.intentSender).build())
                }
                is BackupEvent.ShowMessage -> ToastHandler.toast(context, event.message)
            }
        }
    }

    BackupContent(
        state = state,
        onBack = { navigationViewModel.navigateTo(Navigation.Back) },
        onConnect = { viewModel.action(BackupIntention.Connect) },
        onDisconnect = { viewModel.action(BackupIntention.Disconnect) },
        onRenameFolder = { viewModel.action(BackupIntention.RenameFolder(it)) },
        onBackUpNow = { viewModel.action(BackupIntention.BackUpNow) },
        onRestore = { viewModel.action(BackupIntention.Restore) },
        onDismissRestoreOffer = { viewModel.action(BackupIntention.DismissRestoreOffer) },
        onBackUpOnMobileData = { viewModel.action(BackupIntention.BackUpOnMobileData) },
        onDismissMobileDataQuestion = { viewModel.action(BackupIntention.DismissMobileDataQuestion) },
    )
}

@Composable
private fun BackupContent(
    state: BackupState,
    onBack: () -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onRenameFolder: (String) -> Unit,
    onBackUpNow: () -> Unit,
    onRestore: () -> Unit,
    onDismissRestoreOffer: () -> Unit,
    onBackUpOnMobileData: () -> Unit = {},
    onDismissMobileDataQuestion: () -> Unit = {},
) {
    var confirmDisconnect by remember { mutableStateOf(false) }
    var confirmRestore by remember { mutableStateOf(false) }
    var isRenamingFolder by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Nocturne.surface)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Nocturne.primary)
            }
            Text(
                text = "Drive backup",
                color = Nocturne.primary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
        }

        DriveAccountCard(
            email = state.connectedEmail,
            isBusy = state.isBusy || state.isTransferring,
            onConnect = onConnect,
            onDisconnect = { confirmDisconnect = true },
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )

        if (state.errorMessage != null) {
            Text(
                text = state.errorMessage,
                color = Nocturne.error,
                fontSize = 14.sp,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
            )
        }

        if (state.connectedEmail != null) {
            BackupCard(
                state = state,
                onRenameFolder = { isRenamingFolder = true },
                onBackUpNow = onBackUpNow,
                onRestore = { confirmRestore = true },
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
        }
    }

    // Shown when the user taps Restore, or offered right after connecting to a Drive that has a backup.
    if (confirmRestore || state.isRestoreOffered) {
        val dismiss = {
            confirmRestore = false
            onDismissRestoreOffer()
        }
        AlertDialog(
            onDismissRequest = dismiss,
            containerColor = Nocturne.surfaceContainerHigh,
            title = {
                Text(
                    text = if (state.isRestoreOffered) "Backup found in your Drive. Restore it?" else "Restore from Drive?",
                    color = Nocturne.onSurface,
                )
            },
            text = {
                Text(
                    "Notes from \"${state.folderName}\" are merged into the notes on this phone:\n\n" +
                        "\u2022 Notes only in the backup are added.\n" +
                        "\u2022 For notes in both places, the copy edited later is kept.\n" +
                        "\u2022 Notes only on this phone are not touched.\n" +
                        "\u2022 Notes you deleted since the last backup are not brought back.\n\n" +
                        "Reminders and voice recordings follow the same rules.",
                    color = Nocturne.onSurfaceVariant,
                    fontSize = 14.sp,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    dismiss()
                    onRestore()
                }) { Text("Restore", color = Nocturne.primary) }
            },
            dismissButton = {
                TextButton(onClick = dismiss) {
                    Text(if (state.isRestoreOffered) "Not now" else "Cancel", color = Nocturne.onSurfaceVariant)
                }
            },
        )
    }

    state.mobileDataQuestionBytes?.let { bytes ->
        AlertDialog(
            onDismissRequest = onDismissMobileDataQuestion,
            containerColor = Nocturne.surfaceContainerHigh,
            title = { Text("Upload recordings on mobile data?", color = Nocturne.onSurface) },
            text = {
                Text(
                    "About ${bytes / (1024 * 1024)} MB of voice recordings are waiting to be backed up, " +
                        "and this phone is not on Wi-Fi.",
                    color = Nocturne.onSurfaceVariant,
                    fontSize = 14.sp,
                )
            },
            confirmButton = {
                TextButton(onClick = onBackUpOnMobileData) { Text("Upload anyway", color = Nocturne.primary) }
            },
            dismissButton = {
                TextButton(onClick = onDismissMobileDataQuestion) { Text("Not now", color = Nocturne.onSurfaceVariant) }
            },
        )
    }

    if (isRenamingFolder) {
        RenameFolderDialog(
            currentName = state.folderName,
            onConfirm = { name ->
                isRenamingFolder = false
                onRenameFolder(name)
            },
            onDismiss = { isRenamingFolder = false },
        )
    }

    if (confirmDisconnect) {
        AlertDialog(
            onDismissRequest = { confirmDisconnect = false },
            containerColor = Nocturne.surfaceContainerHigh,
            title = { Text("Disconnect Google Drive?", color = Nocturne.onSurface) },
            text = {
                Text(
                    "The app will lose access to your Drive. Notes already backed up stay in your Drive.",
                    color = Nocturne.onSurfaceVariant,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDisconnect = false
                    onDisconnect()
                }) { Text("Disconnect", color = Nocturne.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDisconnect = false }) { Text("Cancel", color = Nocturne.primary) }
            },
        )
    }
}

@Composable
private fun DriveAccountCard(
    email: String?,
    isBusy: Boolean,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Nocturne.surfaceContainerLow)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painter = painterResource(R.drawable.ic_cloud),
                contentDescription = null,
                tint = Nocturne.tertiary,
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.size(12.dp))
            Text("Google Drive", color = Nocturne.onSurface, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        }

        if (email == null) {
            Text(
                text = "Back up your notes to a folder in your own Google Drive. " +
                    "The app can only see the files it creates there.",
                color = Nocturne.onSurfaceVariant,
                fontSize = 14.sp,
            )
            Button(
                onClick = onConnect,
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Nocturne.inversePrimary,
                    contentColor = Nocturne.onSurface,
                ),
            ) {
                if (isBusy) BusyIndicator() else Text("Connect Google Drive")
            }
        } else {
            Column {
                Text("Connected as", color = Nocturne.outline, fontSize = 12.sp)
                Spacer(Modifier.height(2.dp))
                Text(email, color = Nocturne.onSurface, fontSize = 15.sp)
            }
            OutlinedButton(onClick = onDisconnect, enabled = !isBusy) {
                if (isBusy) BusyIndicator() else Text("Disconnect", color = Nocturne.onSurfaceVariant)
            }
        }
    }
}

/** The folder, what is waiting to be backed up, and the "Back up now" button. */
@Composable
private fun BackupCard(
    state: BackupState,
    onRenameFolder: () -> Unit,
    onBackUpNow: () -> Unit,
    onRestore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val progress = state.transfer
    val canAct = !state.isBusy && !state.isTransferring
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Nocturne.surfaceContainerLow)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LabeledValue(label = "Folder in Drive", value = state.folderName, modifier = Modifier.weight(1f))
            TextButton(onClick = onRenameFolder, enabled = canAct) {
                Text("Rename", color = Nocturne.primary)
            }
        }

        LabeledValue(label = "Last backup", value = state.lastBackupAt?.let(::formatBackupTime) ?: "Never")

        Text(
            text = when (state.pendingChanges) {
                0 -> "Everything is backed up"
                1 -> "1 change not backed up yet"
                else -> "${state.pendingChanges} changes not backed up yet"
            },
            color = if (state.pendingChanges == 0) Nocturne.onSurfaceVariant else Nocturne.tertiary,
            fontSize = 14.sp,
        )

        if (progress != null) {
            val barModifier = Modifier.fillMaxWidth()
            if (progress.total > 0) {
                LinearProgressIndicator(
                    progress = progress.done.toFloat() / progress.total,
                    color = Nocturne.primary,
                    trackColor = Nocturne.surfaceContainerHighest,
                    modifier = barModifier,
                )
            } else {
                LinearProgressIndicator(
                    color = Nocturne.primary,
                    trackColor = Nocturne.surfaceContainerHighest,
                    modifier = barModifier,
                )
            }
            Text(
                text = when {
                    progress.total == 0 -> "Preparing"
                    progress.isRestore -> "Downloading ${progress.done} of ${progress.total}"
                    else -> "Backing up ${progress.done} of ${progress.total}"
                },
                color = Nocturne.onSurfaceVariant,
                fontSize = 13.sp,
            )
        }

        Button(
            onClick = onBackUpNow,
            enabled = canAct,
            colors = ButtonDefaults.buttonColors(
                containerColor = Nocturne.inversePrimary,
                contentColor = Nocturne.onSurface,
            ),
        ) {
            Text("Back up now")
        }
        OutlinedButton(onClick = onRestore, enabled = canAct) {
            Text("Restore from Drive", color = Nocturne.onSurfaceVariant)
        }
    }
}

@Composable
private fun LabeledValue(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(label, color = Nocturne.outline, fontSize = 12.sp)
        Spacer(Modifier.height(2.dp))
        Text(value, color = Nocturne.onSurface, fontSize = 15.sp)
    }
}

@Composable
private fun RenameFolderDialog(currentName: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(currentName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Nocturne.surfaceContainerHigh,
        title = { Text("Backup folder name", color = Nocturne.onSurface) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(MAX_FOLDER_NAME_LENGTH) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Nocturne.onSurface,
                    unfocusedTextColor = Nocturne.onSurface,
                    focusedBorderColor = Nocturne.primary,
                    unfocusedBorderColor = Nocturne.outline,
                    cursorColor = Nocturne.primary,
                ),
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name) }, enabled = name.isNotBlank()) {
                Text("Save", color = Nocturne.primary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = Nocturne.onSurfaceVariant) }
        },
    )
}

private fun formatBackupTime(epochMillis: Long): String =
    SimpleDateFormat("d/M/yyyy HH:mm", Locale.getDefault()).format(Date(epochMillis))

private const val MAX_FOLDER_NAME_LENGTH = 60

@Composable
private fun BusyIndicator() {
    CircularProgressIndicator(
        color = Nocturne.onSurface,
        strokeWidth = 2.dp,
        modifier = Modifier.size(18.dp),
    )
}

@Preview
@Composable
private fun BackupNotConnectedPreview() {
    BackupContent(BackupState(), onBack = {}, onConnect = {}, onDisconnect = {}, onRenameFolder = {}, onBackUpNow = {}, onRestore = {}, onDismissRestoreOffer = {})
}

@Preview
@Composable
private fun BackupConnectedPreview() {
    BackupContent(
        state = BackupState(
            connectedEmail = "someone@gmail.com",
            folderName = "SecureNotes Backup",
            pendingChanges = 3,
            transfer = TransferProgress(isRestore = false, done = 1, total = 3),
            errorMessage = "Backup stopped: No internet connection. Try again.",
        ),
        onBack = {},
        onConnect = {},
        onDisconnect = {},
        onRenameFolder = {},
        onBackUpNow = {},
        onRestore = {},
        onDismissRestoreOffer = {},
    )
}
