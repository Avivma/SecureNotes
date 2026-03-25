package com.example.securenotes.features.main.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import com.example.securenotes.features.main.ui.model.UiNote
import com.example.securenotes.shared.ui.components.DeleteNoteModalScreen

@Composable
fun ModalsView(
    noteToDelete: UiNote?,
    onConfirmDelete: () -> Unit,
    onDismissDelete: () -> Unit,
) {
    if (noteToDelete != null) {
        BackHandler(onBack = onDismissDelete)
        DeleteNoteModalScreen(
            onConfirm = onConfirmDelete,
            onDismiss = onDismissDelete,
        )
    }
}
