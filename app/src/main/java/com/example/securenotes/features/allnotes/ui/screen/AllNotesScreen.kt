package com.example.securenotes.features.allnotes.ui.screen

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
import com.example.securenotes.shared.ui.locals.LocalNavigationViewModel
import com.example.securenotes.shared.ui.messagehandler.ToastHandler
import com.example.securenotes.shared.ui.model.UiNote
import kotlinx.coroutines.flow.collectLatest

@Composable
fun AllNotesScreen(
    viewModel: AllNotesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val navigationViewModel = LocalNavigationViewModel.current
    var noteToDelete by remember { mutableStateOf<UiNote?>(null) }

    LaunchedEffect(Unit) {
        viewModel.event.collectLatest { event ->
            when (event) {
                is AllNotesEvent.NavigateToModifyNote -> navigationViewModel.navigateTo(Navigation.ToModifyNote(event.noteId))
                is AllNotesEvent.ShowDeleteConfirmation -> noteToDelete = event.note
                is AllNotesEvent.ShowMessage -> ToastHandler.toast(context, event.message)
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
                        onEditNote = { viewModel.action(AllNotesIntention.EditNote(it)) },
                        onDeleteNote = { viewModel.action(AllNotesIntention.RemoveNote(it, displayDialog = true)) },
                        onToggleFavorite = { viewModel.action(AllNotesIntention.ToggleFavorite(it)) },
                    )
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
    }
}
