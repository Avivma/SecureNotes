package com.example.securenotes.features.modifynote.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import com.example.securenotes.shared.ui.components.DeleteNoteModalScreen

@Composable
fun ModalsView(
    showDeleteModal: Boolean,
    onConfirmDelete: () -> Unit,
    onDismissDelete: () -> Unit,
) {
    if (showDeleteModal) {
        BackHandler(onBack = onDismissDelete)
        DeleteNoteModalScreen(
            onConfirm = onConfirmDelete,
            onDismiss = onDismissDelete,
        )
    }
}
