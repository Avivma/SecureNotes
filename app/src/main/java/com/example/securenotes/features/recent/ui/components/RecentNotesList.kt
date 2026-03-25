package com.example.securenotes.features.recent.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.example.securenotes.shared.ui.components.NoteCard
import com.example.securenotes.shared.ui.model.UiNote

@Composable
fun RecentNotesList(
    notes: List<UiNote>,
    onEditNote: (UiNote) -> Unit,
    onDeleteNote: (UiNote) -> Unit,
    onToggleFavorite: (UiNote) -> Unit,
) {
    if (notes.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No recently opened notes.")
        }
        return
    }

    LazyColumn(Modifier.fillMaxSize()) {
        items(notes, key = { it.id }) { note ->
            NoteCard(
                note = note,
                onClick = { onEditNote(note) },
                onDeleteClick = { onDeleteNote(note) },
                onFavoriteClick = { onToggleFavorite(note) },
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun RecentNotesListPreview() {
    val notes = listOf(
        UiNote(1, "Shopping list", "Milk, eggs", 0L, "14.3.26, 10:30", "14.3.26"),
        UiNote(2, "Meeting notes", "Stand-up at 9am", 0L, "13.3.26, 8:00", "13.3.26"),
    )
    MaterialTheme {
        RecentNotesList(notes = notes, onEditNote = {}, onDeleteNote = {}, onToggleFavorite = {})
    }
}
