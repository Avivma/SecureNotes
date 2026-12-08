package com.example.securenotes.shared.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import com.example.securenotes.R
import com.example.securenotes.shared.ui.theme.Nocturne

/** What can be done with a note from a list. A `null` action is left out of the menu. */
class NoteActions(
    val onRename: (() -> Unit)? = null,
    val onDuplicate: (() -> Unit)? = null,
    /** Hands the note's text to another app. */
    val onShare: (() -> Unit)? = null,
    val onDelete: (() -> Unit)? = null,
) {
    val isEmpty: Boolean get() = onRename == null && onDuplicate == null && onShare == null && onDelete == null
}

/** The menu a long press on a note opens. */
@Composable
fun NoteActionsMenu(isOpen: Boolean, actions: NoteActions, onDismiss: () -> Unit) {
    AppDropdownMenu(isOpen = isOpen, onDismiss = onDismiss) {
        actions.onRename?.let {
            AppMenuItem("Rename", rememberVectorPainter(Icons.Default.Edit), onDismiss, onClick = it)
        }
        actions.onDuplicate?.let {
            AppMenuItem("Duplicate", painterResource(R.drawable.ic_copy), onDismiss, onClick = it)
        }
        actions.onShare?.let {
            AppMenuItem("Share", rememberVectorPainter(Icons.Default.Share), onDismiss, onClick = it)
        }
        actions.onDelete?.let {
            // Set apart: it is the only action that loses something.
            AppMenuDivider()
            AppMenuItem("Delete", rememberVectorPainter(Icons.Default.Delete), onDismiss, Nocturne.error, onClick = it)
        }
    }
}
