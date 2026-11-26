package com.example.securenotes.features.reminder.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.securenotes.features.allnotes.ui.components.SectionHeader
import com.example.securenotes.features.reminder.domain.Reminder
import com.example.securenotes.shared.ui.components.CircularLoader
import com.example.securenotes.shared.ui.messagehandler.ToastHandler
import com.example.securenotes.shared.ui.theme.Nocturne

/**
 * The Reminders tab: upcoming reminders (earliest first), then the passed ones
 * (latest first). Tapping one opens it for changes.
 *
 * [isNewReminderRequested] is raised by the home screen's "+" button;
 * [onNewReminderHandled] lowers it once the editor is open.
 */
@Composable
fun RemindersScreen(
    isNewReminderRequested: Boolean,
    onNewReminderHandled: () -> Unit,
    viewModel: RemindersViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isEditorOpen by remember { mutableStateOf(false) }
    var editedReminder by remember { mutableStateOf<Reminder?>(null) }
    val askForNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    LaunchedEffect(isNewReminderRequested) {
        if (isNewReminderRequested) {
            editedReminder = null
            isEditorOpen = true
            onNewReminderHandled()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.event.collect { event ->
            if (event is RemindersEvent.ShowMessage) ToastHandler.toast(context, event.message)
        }
    }

    // Coming back from the phone's settings, the "exact times" hint may no longer apply.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.action(RemindersIntention.RefreshPermissions)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (state.isLoading) {
        CircularLoader()
    } else {
        RemindersList(
            reminders = state.reminders,
            isExactTimeAllowed = state.isExactTimeAllowed,
            onReminderClick = {
                editedReminder = it
                isEditorOpen = true
            },
            onAllowExactTimes = { openExactTimeSettings(context) },
        )
    }

    if (isEditorOpen) {
        val reminder = editedReminder
        ReminderEditorDialog(
            reminder = reminder,
            onSave = { text, remindAt ->
                // Without the permission the reminder is still saved, and the user is told it cannot show.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    askForNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                viewModel.action(RemindersIntention.Save(reminder?.id, text, remindAt))
                isEditorOpen = false
            },
            onDelete = {
                reminder?.let { viewModel.action(RemindersIntention.Delete(it.id)) }
                isEditorOpen = false
            },
            onDismiss = { isEditorOpen = false },
        )
    }
}

@Composable
private fun RemindersList(
    reminders: List<Reminder>,
    isExactTimeAllowed: Boolean,
    onReminderClick: (Reminder) -> Unit,
    onAllowExactTimes: () -> Unit,
) {
    val (passed, upcoming) = reminders.partition { it.remindAt.isPassed() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp),
    ) {
        if (!isExactTimeAllowed) {
            item(key = "exact-times-hint") { ExactTimesHint(onAllowExactTimes) }
        }
        if (reminders.isEmpty()) {
            item(key = "empty") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 120.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("No reminders yet. Tap + to add one.", color = Nocturne.onSurfaceVariant)
                }
            }
        }
        if (upcoming.isNotEmpty()) {
            item(key = "upcoming-header") { SectionHeader("Upcoming", isFavorites = true) }
            items(upcoming, key = { it.id }) { ReminderCard(it, isPassed = false, onClick = { onReminderClick(it) }) }
        }
        if (passed.isNotEmpty()) {
            item(key = "passed-header") { SectionHeader("Passed") }
            items(passed.asReversed(), key = { it.id }) {
                ReminderCard(it, isPassed = true, onClick = { onReminderClick(it) })
            }
        }
    }
}

@Composable
private fun ReminderCard(reminder: Reminder, isPassed: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (isPassed) Nocturne.surfaceContainerLow else Nocturne.surfaceContainer)
            .clickable(onClick = onClick)
            .padding(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Default.Notifications,
            contentDescription = null,
            tint = if (isPassed) Nocturne.outline.copy(alpha = 0.5f) else Nocturne.primary,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = reminder.text,
                color = if (isPassed) Nocturne.onSurfaceVariant else Nocturne.onSurface,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = reminder.remindAt.asReminderText(),
                color = if (isPassed) Nocturne.outline else Nocturne.tertiary,
                fontSize = 13.sp,
            )
        }
    }
}

@Composable
private fun ExactTimesHint(onAllow: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Nocturne.surfaceContainerLow)
            .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
    ) {
        Text(
            "Exact times are not allowed for this app, so the phone may show reminders late.",
            color = Nocturne.onSurfaceVariant,
            fontSize = 13.sp,
        )
        TextButton(onClick = onAllow, modifier = Modifier.align(Alignment.End)) {
            Text("Allow exact times", color = Nocturne.primary)
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF111125)
@Composable
private fun RemindersListPreview() {
    RemindersList(
        reminders = listOf(
            Reminder(1, "Call the dentist", 1_000L, isNotified = true),
            Reminder(2, "Renew the car insurance before it runs out", 4_102_444_800_000L),
        ),
        isExactTimeAllowed = false,
        onReminderClick = {},
        onAllowExactTimes = {},
    )
}
