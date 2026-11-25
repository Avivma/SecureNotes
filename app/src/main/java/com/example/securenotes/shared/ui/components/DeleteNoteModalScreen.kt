package com.example.securenotes.shared.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.example.securenotes.shared.ui.theme.Nocturne

/** Asks before a note is deleted. A dialog in the middle of the screen, like the app's other questions. */
@Composable
fun DeleteNoteModalScreen(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Nocturne.surfaceContainerHigh,
        title = { Text("Delete note?", color = Nocturne.onSurface) },
        text = { Text("Are you sure you want to delete this note?", color = Nocturne.onSurfaceVariant) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text("Delete", color = Nocturne.error) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = Nocturne.primary) }
        },
    )
}
