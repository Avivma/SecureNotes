package com.example.securenotes.shared.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.securenotes.R
import com.example.securenotes.shared.ui.model.UiNote
import com.example.securenotes.shared.ui.theme.Nocturne

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoteCard(
    note: UiNote,
    onClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    isFavoriteSection: Boolean = false,
    showDragHandle: Boolean = false,
    dragHandleModifier: Modifier = Modifier,
    /** Actions of the long-press menu. Without any, a long press does nothing. */
    actions: NoteActions = NoteActions(),
) {
    val hasMenu = !actions.isEmpty
    var isMenuOpen by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val bgColor = if (isFavoriteSection) Nocturne.surfaceContainer else Nocturne.surfaceContainerLow

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .combinedClickable(
                onClick = onClick,
                onLongClick = if (hasMenu) {
                    {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        isMenuOpen = true
                    }
                } else {
                    null
                },
            )
            .padding(20.dp),
    ) {
        NoteActionsMenu(isOpen = isMenuOpen, actions = actions, onDismiss = { isMenuOpen = false })
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            if (showDragHandle) {
                Icon(
                    painter = painterResource(R.drawable.ic_drag_handle),
                    contentDescription = "Reorder",
                    tint = Nocturne.outline.copy(alpha = 0.4f),
                    modifier = dragHandleModifier
                        .padding(end = 12.dp)
                        .size(20.dp)
                        .align(Alignment.CenterVertically),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = note.title.ifEmpty { "(untitled)" },
                    color = Nocturne.onSurface,
                    fontSize = 17.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    maxLines = 2,
                )
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = note.lastModifiedTextShort,
                        color = Nocturne.outline,
                        fontSize = 12.sp,
                    )
                    // Star at bottom-right, aligned with date
                    Spacer(Modifier.weight(1f))
                    IconButton(
                        onClick = onFavoriteClick,
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = if (note.isFavorite) "Remove from favorites" else "Add to favorites",
                            tint = if (note.isFavorite) Nocturne.tertiary.copy(alpha = 0.6f) else Nocturne.outline.copy(alpha = 0.3f),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF111125, name = "Note card – favorite")
@Composable
private fun NoteCardFavoritePreview() {
    MaterialTheme {
        NoteCard(
            note = UiNote(1, "Manifesto for Midnight Creativity", "", 0L, "Updated 2 hours ago", "2h ago", isFavorite = true),
            onClick = {},
            onFavoriteClick = {},
            isFavoriteSection = true,
            showDragHandle = true,
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF111125, name = "Note card – regular")
@Composable
private fun NoteCardRegularPreview() {
    MaterialTheme {
        NoteCard(
            note = UiNote(2, "Weekly Sync Meeting Notes", "", 0L, "Oct 24", "Oct 24"),
            onClick = {},
            onFavoriteClick = {},
            isFavoriteSection = false,
            showDragHandle = true,
        )
    }
}
