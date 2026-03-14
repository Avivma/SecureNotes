package com.example.securenotes.features.main.ui.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.securenotes.features.main.ui.MainViewModel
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
    val onOpenMenu: () -> Unit,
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

    noteToDelete?.let { note ->
        AlertDialog(
            onDismissRequest = { noteToDelete = null },
            title = { Text("Delete Note") },
            text = { Text("Are you sure you want to delete this note?") },
            confirmButton = {
                TextButton(onClick = {
                    noteToDelete = null
                    viewModel.action(MainIntention.RemoveNote(note))
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { noteToDelete = null }) { Text("Cancel") }
            }
        )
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
            onOpenMenu = { menuExpanded = true },
        )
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
            Box {
                FloatingActionButton(onClick = actions.onOpenMenu) {
                    Icon(Icons.Default.MoreVert, contentDescription = "More options")
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { onMenuExpandChange(false) }
                ) {
                    DropdownMenuItem(
                        text = { Text("Search") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        onClick = {
                            onMenuExpandChange(false)
                            actions.onOpenSearch()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Add note") },
                        leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                        onClick = {
                            onMenuExpandChange(false)
                            actions.onAddNote()
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (val s = state) {
                MainState.Loading -> CircularLoader()
                is MainState.DisplayNotes -> {
                    if (s.notes.isEmpty()) {
                        Text(
                            text = "No notes yet. Tap + to add one.",
                            modifier = Modifier.align(Alignment.Center)
                        )
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(s.notes, key = { it.id }) { note ->
                                NoteCard(
                                    note = note,
                                    onClick = { actions.onEditNote(note) },
                                    onDeleteClick = { actions.onDeleteNote(note) }
                                )
                            }
                        }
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
            actions = MainActions({}, {}, {}, {}, {})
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
            actions = MainActions({}, {}, {}, {}, {})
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
            actions = MainActions({}, {}, {}, {}, {})
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NoteCard(
    note: UiNote,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = note.title.ifEmpty { "(untitled)" },
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = note.lastModifiedTextShort,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(onClick = onDeleteClick) {
                Icon(Icons.Default.Delete, contentDescription = "Delete note")
            }
        }
    }
}
