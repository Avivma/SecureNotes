package com.example.securenotes.shared.search.ui.compose

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.securenotes.navigation.Navigation
import com.example.securenotes.shared.search.domain.model.SearchDialogNoteModel
import com.example.securenotes.shared.search.ui.SearchDialogViewModel
import com.example.securenotes.shared.search.ui.state.SearchDialogIntention
import com.example.securenotes.shared.search.ui.state.SearchDialogState
import com.example.securenotes.shared.search.ui.state.SearchEvent
import com.example.securenotes.shared.ui.components.SimpleVerticalScreen
import com.example.securenotes.shared.ui.locals.LocalNavigationViewModel
import com.example.securenotes.shared.ui.messagehandler.ToastHandler
import kotlinx.coroutines.flow.collectLatest

data class SearchActions(
    val onQueryChange: (String) -> Unit,
    val onSearch: () -> Unit,
    val onClear: () -> Unit,
    val onNoteClick: (SearchDialogNoteModel) -> Unit,
)

@Composable
fun SearchScreen(viewModel: SearchDialogViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val navigationViewModel = LocalNavigationViewModel.current
    var localQuery by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        viewModel.action(SearchDialogIntention.RefreshSearch)
        viewModel.event.collectLatest { event ->
            when (event) {
                is SearchEvent.NavigateToModifyNote ->
                    navigationViewModel.navigateTo(Navigation.ToModifyNote(event.noteId, event.searchText))
                is SearchEvent.ShowMessage -> ToastHandler.toast(context, event.message)
            }
        }
    }

    DisplaySearchScreen(
        state = state,
        query = localQuery,
        actions = SearchActions(
            onQueryChange = { query ->
                localQuery = query
                viewModel.action(SearchDialogIntention.TextChanged(query))
            },
            onSearch = { viewModel.action(SearchDialogIntention.Search) },
            onClear = {
                localQuery = ""
                viewModel.action(SearchDialogIntention.ClearSearch)
            },
            onNoteClick = { viewModel.action(SearchDialogIntention.NoteClicked(it)) },
        )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DisplaySearchScreen(
    state: SearchDialogState,
    query: String,
    actions: SearchActions,
) {
    SimpleVerticalScreen(modifier = Modifier.padding(16.dp)) {
        Text(
            text = "Search Notes",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = actions.onQueryChange,
                modifier = Modifier.weight(1f),
                singleLine = true,
                placeholder = { Text("Search...") },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = actions.onClear) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear")
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { actions.onSearch() })
            )
            if (query.isNotEmpty()) {
                IconButton(onClick = actions.onSearch) {
                    Icon(Icons.Default.Search, contentDescription = "Search")
                }
            }
        }

        when (val s = state) {
            SearchDialogState.Idle -> {}
            is SearchDialogState.DisplayNotes -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 8.dp)
                ) {
                    items(s.notes, key = { it.id }) { note ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            onClick = { actions.onNoteClick(note) }
                        ) {
                            Text(
                                text = note.title.ifEmpty { "(untitled)" },
                                modifier = Modifier.padding(12.dp),
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, name = "Search – empty")
@Composable
private fun DisplaySearchEmptyPreview() {
    MaterialTheme {
        DisplaySearchScreen(
            state = SearchDialogState.Idle,
            query = "",
            actions = SearchActions({}, {}, {}, {})
        )
    }
}

@Preview(showBackground = true, name = "Search – with results")
@Composable
private fun DisplaySearchWithResultsPreview() {
    MaterialTheme {
        DisplaySearchScreen(
            state = SearchDialogState.DisplayNotes(
                listOf(
                    SearchDialogNoteModel(1, "Shopping list"),
                    SearchDialogNoteModel(2, "Shopping for birthday"),
                    SearchDialogNoteModel(3, ""),
                )
            ),
            query = "shopping",
            actions = SearchActions({}, {}, {}, {})
        )
    }
}
