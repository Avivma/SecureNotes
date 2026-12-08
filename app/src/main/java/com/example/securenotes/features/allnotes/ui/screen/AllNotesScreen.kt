package com.example.securenotes.features.allnotes.ui.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.securenotes.features.allnotes.ui.AllNotesViewModel
import com.example.securenotes.features.allnotes.ui.components.DraggableNoteList
import com.example.securenotes.features.allnotes.ui.state.AllNotesEvent
import com.example.securenotes.features.allnotes.ui.state.AllNotesIntention
import com.example.securenotes.features.allnotes.ui.state.AllNotesState
import com.example.securenotes.navigation.Navigation
import com.example.securenotes.shared.ui.components.CircularLoader
import com.example.securenotes.shared.ui.components.EmptyNotesView
import com.example.securenotes.shared.ui.components.ModalsView
import com.example.securenotes.shared.ui.components.NoteActions
import com.example.securenotes.shared.ui.components.RenameNoteDialog
import com.example.securenotes.shared.ui.locals.LocalNavigationViewModel
import com.example.securenotes.shared.share.send
import com.example.securenotes.shared.ui.messagehandler.ToastHandler
import com.example.securenotes.shared.ui.model.UiNote
import com.example.securenotes.shared.ui.theme.Nocturne
import kotlinx.coroutines.flow.collectLatest

@Composable
fun AllNotesScreen(
    viewModel: AllNotesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val navigationViewModel = LocalNavigationViewModel.current
    var noteToDelete by remember { mutableStateOf<UiNote?>(null) }
    var noteToRename by remember { mutableStateOf<UiNote?>(null) }
    var selectedNotes by remember { mutableStateOf<Set<Int>>(emptySet()) }
    val isSelectionMode = selectedNotes.isNotEmpty()

    LaunchedEffect(Unit) {
        viewModel.event.collectLatest { event ->
            when (event) {
                is AllNotesEvent.NavigateToModifyNote -> navigationViewModel.navigateTo(Navigation.ToModifyNote(event.noteId))
                is AllNotesEvent.ShowDeleteConfirmation -> noteToDelete = event.note
                is AllNotesEvent.ShowMessage -> ToastHandler.toast(context, event.message)
                is AllNotesEvent.Share -> context.send(event.share)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (val s = state) {
            AllNotesState.Loading -> CircularLoader()
            is AllNotesState.Display -> {
                if (s.favoriteNotes.isEmpty() && s.regularNotes.isEmpty()) {
                    EmptyNotesView()
                } else {
                    DraggableNoteList(
                        favoriteNotes = s.favoriteNotes,
                        regularNotes = s.regularNotes,
                        onReorderFavorites = { viewModel.action(AllNotesIntention.ReorderFavorites(it)) },
                        onReorderRegular = { viewModel.action(AllNotesIntention.ReorderRegular(it)) },
                        onEditNote = { note ->
                            if (isSelectionMode) {
                                selectedNotes = if (note.id in selectedNotes) {
                                    selectedNotes - note.id
                                } else {
                                    selectedNotes + note.id
                                }
                            } else {
                                viewModel.action(AllNotesIntention.EditNote(note))
                            }
                        },
                        onToggleFavorite = { viewModel.action(AllNotesIntention.ToggleFavorite(it)) },
                        noteActions = { note ->
                            NoteActions(
                                onRename = { noteToRename = note },
                                onDuplicate = { viewModel.action(AllNotesIntention.DuplicateNote(note)) },
                                onShare = { viewModel.action(AllNotesIntention.ShareNote(note)) },
                                onDelete = { noteToDelete = note },
                            )
                        },
                    )
                }
            }
        }

        // Multi-select delete bar
        AnimatedVisibility(
            visible = isSelectionMode,
            enter = slideInVertically { -it },
            exit = slideOutVertically { -it },
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Nocturne.surfaceContainerHighest)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { selectedNotes = emptySet() }) {
                    Icon(Icons.Default.Close, contentDescription = "Cancel", tint = Nocturne.onSurface)
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${selectedNotes.size} selected",
                    color = Nocturne.onSurface,
                    fontSize = 16.sp,
                )
                Spacer(Modifier.weight(1f))
                IconButton(onClick = {
                    val allNotes = (state as? AllNotesState.Display)?.let { s ->
                        s.favoriteNotes + s.regularNotes
                    } ?: emptyList()
                    val notesToRemove = allNotes.filter { it.id in selectedNotes }
                    if (notesToRemove.size == 1) {
                        noteToDelete = notesToRemove.first()
                    } else {
                        notesToRemove.forEach { viewModel.action(AllNotesIntention.RemoveNote(it, displayDialog = true)) }
                    }
                    selectedNotes = emptySet()
                }) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete selected", tint = Nocturne.error)
                }
            }
        }

        ModalsView(
            noteToDelete = noteToDelete,
            onConfirmDelete = {
                noteToDelete?.let { note -> viewModel.action(AllNotesIntention.RemoveNote(note)) }
                noteToDelete = null
            },
            onDismissDelete = { noteToDelete = null },
        )

        noteToRename?.let { note ->
            RenameNoteDialog(
                currentTitle = note.title,
                onConfirm = { title ->
                    viewModel.action(AllNotesIntention.RenameNote(note, title))
                    noteToRename = null
                },
                onDismiss = { noteToRename = null },
            )
        }
    }
}
