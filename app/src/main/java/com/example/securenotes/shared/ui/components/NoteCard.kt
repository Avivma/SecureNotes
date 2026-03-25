package com.example.securenotes.shared.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.securenotes.R
import com.example.securenotes.shared.ui.model.UiNote

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteCard(
    note: UiNote,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    showDragHandle: Boolean = false,
    dragHandleModifier: Modifier = Modifier,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = if (showDragHandle) 0.dp else 12.dp, top = 12.dp, end = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showDragHandle) {
                Icon(
                    painter = painterResource(R.drawable.ic_drag_handle),
                    contentDescription = "Reorder",
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                    modifier = dragHandleModifier.padding(start = 4.dp, end = 4.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = note.title.ifEmpty { "(untitled)" },
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = note.lastModifiedTextShort,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            IconButton(onClick = onFavoriteClick) {
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = if (note.isFavorite) "Remove from favorites" else "Add to favorites",
                    tint = if (note.isFavorite) Color(0xFFFFB300) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                )
            }
            IconButton(onClick = onDeleteClick) {
                Icon(Icons.Default.Delete, contentDescription = "Delete note")
            }
        }
    }
}

@Preview(showBackground = true, name = "Note card – not favorite")
@Composable
private fun NoteCardPreview() {
    MaterialTheme {
        NoteCard(
            note = UiNote(1, "Shopping list", "Milk, eggs", 0L, "14.3.26, 10:30", "14.3.26", isFavorite = false),
            onClick = {},
            onDeleteClick = {},
            onFavoriteClick = {},
        )
    }
}

@Preview(showBackground = true, name = "Note card – with drag handle")
@Composable
private fun NoteCardDragHandlePreview() {
    MaterialTheme {
        NoteCard(
            note = UiNote(1, "Shopping list", "Milk, eggs", 0L, "14.3.26, 10:30", "14.3.26", isFavorite = true),
            onClick = {},
            onDeleteClick = {},
            onFavoriteClick = {},
            showDragHandle = true,
        )
    }
}
