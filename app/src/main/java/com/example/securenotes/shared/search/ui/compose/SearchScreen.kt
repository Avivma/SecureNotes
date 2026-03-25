package com.example.securenotes.shared.search.ui.compose

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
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
            modifier = Modifier.padding(bottom = 16.dp),
        )

        TextField(
            value = query,
            onValueChange = actions.onQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp)),
            singleLine = true,
            placeholder = { Text("Search...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = actions.onClear) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear")
                    }
                }
            },
            colors = TextFieldDefaults.textFieldColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { actions.onSearch() }),
        )

        Spacer(Modifier.height(12.dp))

        when (val s = state) {
            SearchDialogState.Idle -> {}
            is SearchDialogState.DisplayNotes -> {
                if (s.notes.isEmpty()) {
                    Text(
                        text = "No results found.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 16.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(s.notes, key = { it.id }) { note ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                shape = RoundedCornerShape(12.dp),
                                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                                onClick = { actions.onNoteClick(note) },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = note.title.ifEmpty { "(untitled)" },
                                            style = MaterialTheme.typography.bodyLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Icon(
                                        Icons.Default.Search,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                    )
                                }
                            }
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
