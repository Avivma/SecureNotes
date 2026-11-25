package com.example.securenotes.features.recent.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.securenotes.shared.ui.components.NoteActions
import com.example.securenotes.shared.ui.components.NoteCard
import com.example.securenotes.shared.ui.model.UiNote
import com.example.securenotes.shared.ui.theme.Nocturne

@Composable
fun RecentNotesList(
    notes: List<UiNote>,
    onEditNote: (UiNote) -> Unit,
    onToggleFavorite: (UiNote) -> Unit,
    noteActions: (UiNote) -> NoteActions,
) {
    if (notes.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No recently opened notes.", color = Nocturne.onSurfaceVariant)
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        items(notes, key = { it.id }) { note ->
            NoteCard(
                note = note,
                onClick = { onEditNote(note) },
                onFavoriteClick = { onToggleFavorite(note) },
                actions = noteActions(note),
            )
        }
    }
}
