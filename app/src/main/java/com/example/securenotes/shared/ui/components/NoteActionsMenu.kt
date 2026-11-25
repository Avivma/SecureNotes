package com.example.securenotes.shared.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Divider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.securenotes.R
import com.example.securenotes.shared.ui.theme.Nocturne

/** What can be done with a note from a list. A `null` action is left out of the menu. */
class NoteActions(
    val onRename: (() -> Unit)? = null,
    val onDuplicate: (() -> Unit)? = null,
    val onDelete: (() -> Unit)? = null,
) {
    val isEmpty: Boolean get() = onRename == null && onDuplicate == null && onDelete == null
}

/** The menu a long press on a note opens, in the app's dark colors. */
@Composable
fun NoteActionsMenu(isOpen: Boolean, actions: NoteActions, onDismiss: () -> Unit) {
    // This Material version takes the menu's background and corners only from the theme.
    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme.copy(
            surface = Nocturne.surfaceContainerHighest,
            surfaceTint = Color.Transparent,
        ),
        shapes = MaterialTheme.shapes.copy(extraSmall = RoundedCornerShape(16.dp)),
    ) {
        DropdownMenu(
            expanded = isOpen,
            onDismissRequest = onDismiss,
            modifier = Modifier.widthIn(min = 200.dp),
        ) {
            actions.onRename?.let { onRename ->
                MenuAction("Rename", rememberVectorPainter(Icons.Default.Edit), Nocturne.onSurface) {
                    onDismiss()
                    onRename()
                }
            }
            actions.onDuplicate?.let { onDuplicate ->
                MenuAction("Duplicate", painterResource(R.drawable.ic_copy), Nocturne.onSurface) {
                    onDismiss()
                    onDuplicate()
                }
            }
            actions.onDelete?.let { onDelete ->
                // Set apart: it is the only action that loses something.
                Divider(color = Nocturne.outline.copy(alpha = 0.2f))
                MenuAction("Delete", rememberVectorPainter(Icons.Default.Delete), Nocturne.error) {
                    onDismiss()
                    onDelete()
                }
            }
        }
    }
}

@Composable
private fun MenuAction(label: String, icon: Painter, color: Color, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label, color = color, fontSize = 15.sp) },
        leadingIcon = { Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp)) },
        onClick = onClick,
    )
}
