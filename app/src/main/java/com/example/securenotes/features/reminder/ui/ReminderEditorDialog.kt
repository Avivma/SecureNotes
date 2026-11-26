package com.example.securenotes.features.reminder.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.securenotes.features.reminder.domain.Reminder
import com.example.securenotes.shared.ui.theme.Nocturne

/**
 * Creates a reminder ([reminder] `null`) or changes one: its text and its time.
 * An existing reminder can also be put in the phone's calendar or deleted.
 */
@Composable
fun ReminderEditorDialog(
    reminder: Reminder?,
    onSave: (text: String, remindAt: Long) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var text by remember { mutableStateOf(reminder?.text.orEmpty()) }
    var remindAt by remember { mutableStateOf(reminder?.remindAt) }
    val focusRequester = remember { FocusRequester() }
    val canSave = text.isNotBlank() && remindAt != null

    // A new reminder starts with the keyboard open on its text.
    LaunchedEffect(Unit) {
        if (reminder == null) focusRequester.requestFocus()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Nocturne.surfaceContainerHigh,
        title = { Text(if (reminder == null) "New reminder" else "Reminder", color = Nocturne.onSurface) },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(MAX_TEXT_LENGTH) },
                    placeholder = { Text("Remind me to...", color = Nocturne.outline) },
                    maxLines = 4,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Nocturne.onSurface,
                        unfocusedTextColor = Nocturne.onSurface,
                        cursorColor = Nocturne.primary,
                        focusedBorderColor = Nocturne.primary,
                        unfocusedBorderColor = Nocturne.outlineVariant,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                )
                Spacer(Modifier.height(12.dp))
                val time = remindAt
                DialogAction(
                    label = time?.asReminderText() ?: "Pick date and time",
                    icon = Icons.Default.Notifications,
                    color = if (time != null && time.isPassed()) Nocturne.error else Nocturne.primary,
                    onClick = { pickDateAndTime(context, startAt = time) { remindAt = it } },
                )
                if (time != null && time.isPassed()) {
                    Text(
                        "This time has passed. Pick a new time to be reminded again.",
                        color = Nocturne.outline,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                }
                if (time != null && text.isNotBlank()) {
                    DialogAction("Add to calendar", Icons.Default.DateRange, Nocturne.onSurface) {
                        addToCalendar(context, text.trim(), time)
                    }
                }
                if (reminder != null) {
                    DialogAction("Delete reminder", Icons.Default.Delete, Nocturne.error, onDelete)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { remindAt?.let { onSave(text, it) } }, enabled = canSave) {
                Text("Save", color = if (canSave) Nocturne.primary else Nocturne.outline.copy(alpha = 0.4f))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = Nocturne.onSurfaceVariant) }
        },
    )
}

@Composable
private fun DialogAction(label: String, icon: ImageVector, color: Color, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, color = color, fontSize = 15.sp)
    }
}

private const val MAX_TEXT_LENGTH = 200
