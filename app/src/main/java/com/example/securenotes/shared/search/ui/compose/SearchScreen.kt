package com.example.securenotes.shared.search.ui.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.securenotes.navigation.Navigation
import com.example.securenotes.shared.search.domain.model.SearchDialogNoteModel
import com.example.securenotes.shared.search.ui.SearchDialogViewModel
import com.example.securenotes.shared.search.ui.state.SearchDialogIntention
import com.example.securenotes.shared.search.ui.state.SearchDialogState
import com.example.securenotes.shared.search.ui.state.SearchEvent
import com.example.securenotes.shared.ui.locals.LocalNavigationViewModel
import com.example.securenotes.shared.ui.messagehandler.ToastHandler
import com.example.securenotes.shared.ui.theme.Nocturne
import kotlinx.coroutines.flow.collectLatest

data class SearchActions(
    val onQueryChange: (String) -> Unit,
    val onSearch: () -> Unit,
    val onClear: () -> Unit,
    val onNoteClick: (SearchDialogNoteModel) -> Unit,
    val onBack: () -> Unit,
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
            onBack = { navigationViewModel.navigateTo(Navigation.Back) },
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
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Nocturne.surface.copy(alpha = 0.95f))
            .statusBarsPadding()
    ) {
        // Search header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = actions.onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Nocturne.onSurfaceVariant)
            }
            TextField(
                value = query,
                onValueChange = actions.onQueryChange,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .focusRequester(focusRequester),
                singleLine = true,
                placeholder = { Text("Search notes...", color = Nocturne.onSurfaceVariant) },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null, tint = Nocturne.onSurfaceVariant)
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = actions.onClear) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear", tint = Nocturne.onSurfaceVariant)
                        }
                    }
                },
                colors = TextFieldDefaults.textFieldColors(
                    containerColor = Nocturne.surfaceContainerHigh,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    cursorColor = Nocturne.primary,
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { actions.onSearch() }),
            )
        }

        // Separator
        Spacer(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Nocturne.outlineVariant.copy(alpha = 0.1f))
        )

        // Results
        when (val s = state) {
            SearchDialogState.Idle -> {}
            is SearchDialogState.DisplayNotes -> {
                if (s.notes.isEmpty() && query.isNotEmpty()) {
                    Text(
                        text = "No results found.",
                        color = Nocturne.onSurfaceVariant,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(24.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        items(s.notes, key = { it.id }) { note ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { actions.onNoteClick(note) }
                                    .padding(horizontal = 8.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Default.Search,
                                    contentDescription = null,
                                    tint = Nocturne.outline,
                                    modifier = Modifier.padding(end = 12.dp),
                                )
                                Text(
                                    text = note.title.ifEmpty { "(untitled)" },
                                    color = Nocturne.onSurfaceVariant,
                                    fontSize = 15.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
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
            actions = SearchActions({}, {}, {}, {}, {}),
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
                    SearchDialogNoteModel(1, "Midnight Manifesto"),
                    SearchDialogNoteModel(2, "Violet Tower project"),
                    SearchDialogNoteModel(3, ""),
                )
            ),
            query = "midnight",
            actions = SearchActions({}, {}, {}, {}, {}),
        )
    }
}
