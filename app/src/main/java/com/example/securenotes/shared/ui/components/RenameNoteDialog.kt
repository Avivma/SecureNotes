package com.example.securenotes.shared.ui.components

import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.example.securenotes.shared.ui.theme.Nocturne

/** Asks for a new title. Opens with the whole current title selected, ready to be typed over. */
@Composable
fun RenameNoteDialog(currentTitle: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var title by remember { mutableStateOf(TextFieldValue(currentTitle, TextRange(0, currentTitle.length))) }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Nocturne.surfaceContainerHigh,
        title = { Text("Rename note", color = Nocturne.onSurface) },
        text = {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                singleLine = true,
                placeholder = { Text("Note title", color = Nocturne.outline) },
                modifier = Modifier.focusRequester(focusRequester),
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
            TextButton(onClick = { onConfirm(title.text) }) { Text("Save", color = Nocturne.primary) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = Nocturne.onSurfaceVariant) }
        },
    )
}
