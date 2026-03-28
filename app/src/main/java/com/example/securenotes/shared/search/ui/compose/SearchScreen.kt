package com.example.securenotes.shared.search.ui.compose

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.securenotes.R
import com.example.securenotes.navigation.Navigation
import com.example.securenotes.shared.search.domain.model.SearchDialogNoteModel
import com.example.securenotes.shared.search.ui.SearchDialogViewModel
import com.example.securenotes.shared.search.ui.state.SearchDialogIntention
import com.example.securenotes.shared.search.ui.state.SearchDialogState
import com.example.securenotes.shared.search.ui.state.SearchEvent
import com.example.securenotes.shared.ui.locals.LocalNavigationViewModel
import com.example.securenotes.shared.ui.messagehandler.ToastHandler
import com.example.securenotes.shared.ui.theme.Nocturne
import com.example.securenotes.shared.utils.formatHumanFriendlyShort
import kotlinx.coroutines.flow.collectLatest

data class SearchActions(
    val onQueryChange: (String) -> Unit,
    val onSearch: () -> Unit,
    val onClear: () -> Unit,
    val onNoteClick: (SearchDialogNoteModel) -> Unit,
    val onBack: () -> Unit,
    val onRecentClick: (String) -> Unit,
    val onClearRecentSearches: () -> Unit,
)

@Composable
fun SearchScreen(viewModel: SearchDialogViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val navigationViewModel = LocalNavigationViewModel.current
    var localQuery by remember { mutableStateOf("") }

    BackHandler {
        if (state is SearchDialogState.DisplayNotes || localQuery.isNotEmpty()) {
            localQuery = ""
            viewModel.action(SearchDialogIntention.ClearSearch)
        } else {
            navigationViewModel.navigateTo(Navigation.Back)
        }
    }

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
        recentSearches = recentSearches,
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
            onRecentClick = { query ->
                localQuery = query
                viewModel.action(SearchDialogIntention.TextChanged(query))
                viewModel.action(SearchDialogIntention.Search)
            },
            onClearRecentSearches = { viewModel.action(SearchDialogIntention.ClearRecentSearches) },
        ),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DisplaySearchScreen(
    state: SearchDialogState,
    query: String,
    recentSearches: List<String>,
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
            .navigationBarsPadding()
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
                textStyle = TextStyle(color = Nocturne.onSurface),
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

        // Content
        when (val s = state) {
            SearchDialogState.Idle -> {
                RecentSearchesSection(
                    recentSearches = recentSearches,
                    onRecentClick = actions.onRecentClick,
                    onClearAll = actions.onClearRecentSearches,
                )
            }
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
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(s.notes, key = { it.id }) { note ->
                            SearchResultCard(note = note, query = query, onClick = { actions.onNoteClick(note) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchResultCard(
    note: SearchDialogNoteModel,
    query: String,
    onClick: () -> Unit,
) {
    val title = note.title.ifEmpty { "(untitled)" }
    val matchLocation = getMatchLocation(note, query)
    val modifiedText = note.updatedAt.formatHumanFriendlyShort()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Nocturne.surfaceContainerLow)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Column {
            Text(
                text = highlightQuery(title, query),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (modifiedText.isNotEmpty()) {
                    Text(
                        text = "Modified $modifiedText",
                        color = Nocturne.outline,
                        fontSize = 12.sp,
                    )
                }
                if (modifiedText.isNotEmpty() && matchLocation.isNotEmpty()) {
                    Spacer(Modifier.width(8.dp))
                }
                if (matchLocation.isNotEmpty()) {
                    Text(
                        text = matchLocation.uppercase(),
                        color = Nocturne.tertiary.copy(alpha = 0.65f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.5.sp,
                        modifier = Modifier
                            .border(
                                width = 1.dp,
                                color = Nocturne.tertiary.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(4.dp),
                            )
                            .background(
                                Nocturne.tertiary.copy(alpha = 0.04f),
                                RoundedCornerShape(4.dp),
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                if (note.isFavorite) {
                    Spacer(Modifier.weight(1f))
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = null,
                        tint = Nocturne.outline,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
    }
}

private fun highlightQuery(text: String, query: String) = buildAnnotatedString {
    if (query.isBlank()) {
        withStyle(SpanStyle(color = Nocturne.onSurface)) { append(text) }
        return@buildAnnotatedString
    }
    val lowerText = text.lowercase()
    val lowerQuery = query.lowercase()
    var start = 0
    while (start < text.length) {
        val index = lowerText.indexOf(lowerQuery, start)
        if (index == -1) {
            withStyle(SpanStyle(color = Nocturne.onSurface)) { append(text.substring(start)) }
            break
        }
        if (index > start) {
            withStyle(SpanStyle(color = Nocturne.onSurface)) { append(text.substring(start, index)) }
        }
        withStyle(SpanStyle(color = Nocturne.onSurface, fontWeight = FontWeight.ExtraBold)) {
            append(text.substring(index, index + query.length))
        }
        start = index + query.length
    }
}

private fun getMatchLocation(note: SearchDialogNoteModel, query: String): String {
    if (query.isBlank()) return ""
    val inTitle = note.title.contains(query, ignoreCase = true)
    val inContent = note.content.contains(query, ignoreCase = true)
    return when {
        inTitle && inContent -> "Title & Content"
        inTitle -> "Title"
        inContent -> "Content"
        else -> ""
    }
}

@Composable
private fun RecentSearchesSection(
    recentSearches: List<String>,
    onRecentClick: (String) -> Unit,
    onClearAll: () -> Unit,
) {
    if (recentSearches.isEmpty()) return

    Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "RECENT SEARCHES",
                color = Nocturne.tertiary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp,
            )
            Text(
                text = "Clear all",
                color = Nocturne.onSurfaceVariant,
                fontSize = 12.sp,
                modifier = Modifier
                    .clickable(onClick = onClearAll)
                    .padding(4.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        recentSearches.forEach { query ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onRecentClick(query) }
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painterResource(R.drawable.ic_history),
                    contentDescription = null,
                    tint = Nocturne.outline,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = query,
                    color = Nocturne.onSurface,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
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
            recentSearches = listOf("Midnight Manifesto", "Violet Tower"),
            actions = SearchActions({}, {}, {}, {}, {}, {}, {}),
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
                    SearchDialogNoteModel(1, "Midnight Manifesto", "Some content here", System.currentTimeMillis(), true),
                    SearchDialogNoteModel(2, "Violet Tower project", "Midnight thoughts", System.currentTimeMillis(), false),
                    SearchDialogNoteModel(3, "", "untitled note content", System.currentTimeMillis(), false),
                )
            ),
            query = "midnight",
            recentSearches = emptyList(),
            actions = SearchActions({}, {}, {}, {}, {}, {}, {}),
        )
    }
}
