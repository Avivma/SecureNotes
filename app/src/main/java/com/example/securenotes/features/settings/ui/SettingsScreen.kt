package com.example.securenotes.features.settings.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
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
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.securenotes.BuildConfig
import com.example.securenotes.R
import com.example.securenotes.navigation.Navigation
import com.example.securenotes.shared.ui.locals.LocalNavigationViewModel
import com.example.securenotes.shared.ui.theme.Nocturne

/**
 * The app's settings, opened from the gear on the home screen. It only leads
 * to other places: the app lock, the backup, the phone's own pages for this
 * app's notifications and permissions, and a few words about the app.
 */
@Composable
fun SettingsScreen() {
    val navigationViewModel = LocalNavigationViewModel.current
    val context = LocalContext.current
    SettingsContent(
        onBack = { navigationViewModel.navigateTo(Navigation.Back) },
        onAppLock = { navigationViewModel.navigateTo(Navigation.ToAppLock) },
        onBackup = { navigationViewModel.navigateTo(Navigation.ToBackup) },
        onNotifications = { context.openNotificationSettings() },
        onPermissions = { context.openAppDetails() },
    )
}

@Composable
private fun SettingsContent(
    onBack: () -> Unit,
    onAppLock: () -> Unit,
    onBackup: () -> Unit,
    onNotifications: () -> Unit,
    onPermissions: () -> Unit,
) {
    var isAboutShown by remember { mutableStateOf(false) }
    if (isAboutShown) AboutDialog(onDismiss = { isAboutShown = false })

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
                "Settings",
                color = Nocturne.onSurface,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 4.dp),
            )
        }

        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            Group("SECURITY") {
                SettingsRow(
                    icon = rememberVectorPainter(Icons.Default.Lock),
                    name = "App lock",
                    about = "Fingerprint and pattern",
                    onClick = onAppLock,
                )
            }
            Group("YOUR DATA") {
                SettingsRow(
                    icon = painterResource(R.drawable.ic_cloud),
                    name = "Backup",
                    about = "Google Drive",
                    onClick = onBackup,
                )
            }
            Group("ON THIS PHONE") {
                SettingsRow(
                    icon = rememberVectorPainter(Icons.Default.Notifications),
                    name = "Notifications",
                    about = "How reminders alert you",
                    onClick = onNotifications,
                )
                RowDivider()
                SettingsRow(
                    icon = rememberVectorPainter(Icons.Default.Settings),
                    name = "Permissions",
                    about = "Microphone and alarms",
                    onClick = onPermissions,
                )
            }
            Group("ABOUT") {
                SettingsRow(
                    icon = rememberVectorPainter(Icons.Default.Info),
                    name = "About Secure Notes",
                    about = "Version ${BuildConfig.VERSION_NAME}",
                    onClick = { isAboutShown = true },
                )
            }
        }
    }
}

/** A titled card holding one or more rows. */
@Composable
private fun Group(title: String, rows: @Composable () -> Unit) {
    Text(
        title,
        color = Nocturne.outline,
        fontSize = 11.sp,
        letterSpacing = 1.sp,
        modifier = Modifier.padding(start = 6.dp, top = 16.dp, bottom = 8.dp),
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Nocturne.surfaceContainerHigh),
    ) { rows() }
}

@Composable
private fun SettingsRow(icon: Painter, name: String, about: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(Nocturne.surfaceContainerHighest, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = Nocturne.primary, modifier = Modifier.size(20.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(name, color = Nocturne.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Text(about, color = Nocturne.onSurfaceVariant, fontSize = 13.sp)
        }
        Icon(Icons.Default.KeyboardArrowRight, contentDescription = null, tint = Nocturne.outline)
    }
}

@Composable
private fun RowDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(start = 68.dp)
            .heightIn(min = 1.dp)
            .background(Nocturne.outlineVariant.copy(alpha = 0.5f)),
    )
}

@Composable
private fun AboutDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Nocturne.surfaceContainerHigh,
        title = { Text("Secure Notes", color = Nocturne.onSurface) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                    color = Nocturne.onSurface,
                    fontSize = 14.sp,
                )
                Text(
                    "Notes, reminders and voice recordings, kept on this phone behind your fingerprint or pattern.",
                    color = Nocturne.onSurfaceVariant,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                )
                Text(
                    "A backup goes to your own Google Drive, only if you turn it on. " +
                        "A recording is sent to Google's Gemini only when you ask for its summary or transcript.",
                    color = Nocturne.onSurfaceVariant,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = Nocturne.primary) }
        },
    )
}

/** The phone's page for this app's notifications. */
private fun Context.openNotificationSettings() {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { startActivity(intent) }.onFailure { openAppDetails() }
}

/** The phone's page for this app, where its permissions are. */
private fun Context.openAppDetails() {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { startActivity(intent) }
}

@Preview(showBackground = true, name = "Settings")
@Composable
private fun SettingsPreview() {
    SettingsContent({}, {}, {}, {}, {})
}
