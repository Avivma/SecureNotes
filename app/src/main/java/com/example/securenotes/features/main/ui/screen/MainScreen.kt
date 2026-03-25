package com.example.securenotes.features.main.ui.screen

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.securenotes.features.main.ui.MainViewModel
import com.example.securenotes.features.main.ui.components.DraggableNoteList
import com.example.securenotes.features.main.ui.components.EmptyNotesView
import com.example.securenotes.features.main.ui.components.MainMenuFab
import com.example.securenotes.features.main.ui.components.ModalsView
import com.example.securenotes.features.main.ui.model.UiNote
import com.example.securenotes.features.main.ui.state.MainEvent
import com.example.securenotes.features.main.ui.state.MainIntention
import com.example.securenotes.features.main.ui.state.MainState
import com.example.securenotes.navigation.Navigation
import com.example.securenotes.shared.ui.components.CircularLoader
import com.example.securenotes.shared.ui.locals.LocalNavigationViewModel
import com.example.securenotes.shared.ui.messagehandler.ToastHandler
import kotlinx.coroutines.flow.collectLatest

data class MainActions(
    val onAddNote: () -> Unit,
    val onEditNote: (UiNote) -> Unit,
    val onDeleteNote: (UiNote) -> Unit,
    val onOpenSearch: () -> Unit,
    val onReorder: (List<Int>) -> Unit,
)

@Composable
fun MainScreen(viewModel: MainViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val navigationViewModel = LocalNavigationViewModel.current
    var menuExpanded by remember { mutableStateOf(false) }
    var noteToDelete by remember { mutableStateOf<UiNote?>(null) }

    LaunchedEffect(Unit) {
        viewModel.event.collectLatest { event ->
            when (event) {
                is MainEvent.NavigateToModifyNote -> navigationViewModel.navigateTo(Navigation.ToModifyNote(event.noteId))
                MainEvent.NavigateToSearch -> navigationViewModel.navigateTo(Navigation.ToSearch)
                is MainEvent.ShowDeleteConfirmation -> noteToDelete = event.note
                is MainEvent.ShowMessage -> ToastHandler.toast(context, event.message)
            }
        }
    }

    DisplayMainScreen(
        state = state,
        menuExpanded = menuExpanded,
        onMenuExpandChange = { menuExpanded = it },
        actions = MainActions(
            onAddNote = { viewModel.action(MainIntention.AddNote) },
            onEditNote = { viewModel.action(MainIntention.EditNote(it)) },
            onDeleteNote = { viewModel.action(MainIntention.RemoveNote(it, displayDialog = true)) },
            onOpenSearch = { viewModel.action(MainIntention.OpenSearch) },
            onReorder = { noteIds -> viewModel.action(MainIntention.Reorder(noteIds)) },
        ),
    )

    ModalsView(
        noteToDelete = noteToDelete,
        onConfirmDelete = {
            noteToDelete?.let { note -> viewModel.action(MainIntention.RemoveNote(note)) }
            noteToDelete = null
        },
        onDismissDelete = { noteToDelete = null },
    )
}

@Composable
private fun DisplayMainScreen(
    state: MainState,
    menuExpanded: Boolean,
    onMenuExpandChange: (Boolean) -> Unit,
    actions: MainActions,
) {
    Scaffold(
        floatingActionButton = {
            MainMenuFab(
                expanded = menuExpanded,
                onExpandChange = onMenuExpandChange,
                onAddNote = actions.onAddNote,
                onOpenSearch = actions.onOpenSearch,
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (val s = state) {
                MainState.Loading -> CircularLoader()
                is MainState.DisplayNotes -> {
                    if (s.notes.isEmpty()) {
                        EmptyNotesView()
                    } else {
                        DraggableNoteList(
                            notes = s.notes,
                            onReorder = actions.onReorder,
                            onEditNote = actions.onEditNote,
                            onDeleteNote = actions.onDeleteNote,
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, name = "Main – loading")
@Composable
private fun DisplayMainLoadingPreview() {
    MaterialTheme {
        DisplayMainScreen(
            state = MainState.Loading,
            menuExpanded = false,
            onMenuExpandChange = {},
            actions = MainActions({}, {}, {}, {}, {}),
        )
    }
}

@Preview(showBackground = true, name = "Main – empty list")
@Composable
private fun DisplayMainEmptyPreview() {
    MaterialTheme {
        DisplayMainScreen(
            state = MainState.DisplayNotes(emptyList()),
            menuExpanded = false,
            onMenuExpandChange = {},
            actions = MainActions({}, {}, {}, {}, {}),
        )
    }
}

@Preview(showBackground = true, name = "Main – note list")
@Composable
private fun DisplayMainNoteListPreview() {
    val notes = listOf(
        UiNote(1, "Shopping list", "Milk, eggs", 0L, "14.3.26, 10:30", "14.3.26"),
        UiNote(2, "Meeting notes", "Stand-up at 9am", 0L, "13.3.26, 8:00", "13.3.26"),
        UiNote(3, "", "Untitled note", 0L, "12.3.26, 12:00", "12.3.26"),
    )
    MaterialTheme {
        DisplayMainScreen(
            state = MainState.DisplayNotes(notes),
            menuExpanded = false,
            onMenuExpandChange = {},
            actions = MainActions({}, {}, {}, {}, {}),
        )
    }
}
