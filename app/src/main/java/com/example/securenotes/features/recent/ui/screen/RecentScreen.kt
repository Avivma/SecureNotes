package com.example.securenotes.features.recent.ui.screen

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
import com.example.securenotes.features.recent.ui.RecentViewModel
import com.example.securenotes.features.recent.ui.components.RecentNotesList
import com.example.securenotes.features.recent.ui.state.RecentEvent
import com.example.securenotes.features.recent.ui.state.RecentIntention
import com.example.securenotes.features.recent.ui.state.RecentState
import com.example.securenotes.navigation.Navigation
import com.example.securenotes.shared.ui.components.CircularLoader
import com.example.securenotes.shared.ui.components.ModalsView
import com.example.securenotes.shared.ui.components.NoteActions
import com.example.securenotes.shared.ui.components.RenameNoteDialog
import com.example.securenotes.shared.ui.model.UiNote
import com.example.securenotes.shared.ui.locals.LocalNavigationViewModel
import com.example.securenotes.shared.share.send
import com.example.securenotes.shared.ui.messagehandler.ToastHandler
import kotlinx.coroutines.flow.collectLatest

@Composable
fun RecentScreen(
    viewModel: RecentViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val navigationViewModel = LocalNavigationViewModel.current
    var noteToDelete by remember { mutableStateOf<UiNote?>(null) }
    var noteToRename by remember { mutableStateOf<UiNote?>(null) }

    LaunchedEffect(Unit) {
        viewModel.event.collectLatest { event ->
            when (event) {
                is RecentEvent.NavigateToModifyNote -> navigationViewModel.navigateTo(Navigation.ToModifyNote(event.noteId))
                is RecentEvent.ShowDeleteConfirmation -> noteToDelete = event.note
                is RecentEvent.ShowMessage -> ToastHandler.toast(context, event.message)
                is RecentEvent.Share -> context.send(event.share)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (val concreteState = state) {
            RecentState.Loading -> CircularLoader()
            is RecentState.Display -> {
                RecentNotesList(
                    notes = concreteState.notes,
                    onEditNote = { viewModel.action(RecentIntention.EditNote(it)) },
                    onToggleFavorite = { viewModel.action(RecentIntention.ToggleFavorite(it)) },
                    noteActions = { note ->
                            NoteActions(
                                onRename = { noteToRename = note },
                                onDuplicate = { viewModel.action(RecentIntention.DuplicateNote(note)) },
                                onShare = { viewModel.action(RecentIntention.ShareNote(note)) },
                                onDelete = { noteToDelete = note },
                            )
                        },
                )
            }
        }

        ModalsView(
            noteToDelete = noteToDelete,
            onConfirmDelete = {
                noteToDelete?.let { note -> viewModel.action(RecentIntention.RemoveNote(note)) }
                noteToDelete = null
            },
            onDismissDelete = { noteToDelete = null },
        )

        noteToRename?.let { note ->
            RenameNoteDialog(
                currentTitle = note.title,
                onConfirm = { title ->
                    viewModel.action(RecentIntention.RenameNote(note, title))
                    noteToRename = null
                },
                onDismiss = { noteToRename = null },
            )
        }
    }
}
