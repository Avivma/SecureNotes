package com.example.securenotes.features.modifynote.ui.screen

import android.widget.EditText
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.securenotes.R
import com.example.securenotes.features.modifynote.ui.ModifyNoteViewModel
import com.example.securenotes.features.modifynote.ui.components.BottomBarSection
import com.example.securenotes.features.modifynote.ui.components.ModalsView
import com.example.securenotes.features.modifynote.ui.components.NoteEditorSection
import com.example.securenotes.features.modifynote.ui.components.SearchBarSection
import com.example.securenotes.features.modifynote.ui.components.TimeBarSection
import com.example.securenotes.features.modifynote.ui.state.ModifyNoteEvent
import com.example.securenotes.features.modifynote.ui.state.ModifyNoteIntention
import com.example.securenotes.features.modifynote.ui.state.ModifyNoteUiState
import com.example.securenotes.features.modifynote.ui.utils.ModifyNoteViewsManager.ViewData
import com.example.securenotes.features.modifynote.ui.utils.ModifyNoteViewsManager.ViewFocus
import com.example.securenotes.navigation.Navigation
import com.example.securenotes.shared.search.SearchHelper
import com.example.securenotes.shared.ui.locals.LocalNavigationViewModel
import com.example.securenotes.shared.ui.messagehandler.ToastHandler
import kotlinx.coroutines.flow.collectLatest

data class ModifyNoteActions(
    val onUndo: () -> Unit,
    val onUndoStop: () -> Unit,
    val onRedo: () -> Unit,
    val onRedoStop: () -> Unit,
    val onSave: () -> Unit,
    val onMenuClick: () -> Unit,
    val onSearch: (String) -> Unit,
    val onSearchNext: () -> Unit,
    val onSearchPrev: () -> Unit,
    val onCancelSearch: () -> Unit,
    val onClearSearch: () -> Unit,
    val onRevealSearch: () -> Unit,
    val onDelete: () -> Unit,
    val onTitleChanged: (String) -> Unit,
    val onContentChanged: (String) -> Unit,
    val onTitleFocused: () -> Unit,
    val onContentFocused: () -> Unit,
    val onTitleEditTextReady: (EditText) -> Unit,
    val onContentEditTextReady: (EditText) -> Unit,
)

@Composable
fun ModifyNoteScreen(
    viewModel: ModifyNoteViewModel,
    noteId: Int,
    searchText: String,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val navigationViewModel = LocalNavigationViewModel.current

    var showMenu by remember { mutableStateOf(false) }
    var searchMatchText by remember { mutableStateOf("") }
    var showSearchNav by remember { mutableStateOf(false) }

    var titleEditTextRef by remember { mutableStateOf<EditText?>(null) }
    var contentEditTextRef by remember { mutableStateOf<EditText?>(null) }
    var searchHelper by remember { mutableStateOf<SearchHelper?>(null) }

    LaunchedEffect(noteId) {
        viewModel.action(ModifyNoteIntention.Init(noteId, searchText))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                viewModel.action(ModifyNoteIntention.MinimizedPressed)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.event.collectLatest { event ->
            when (event) {
                is ModifyNoteEvent.ShowMessage -> ToastHandler.toast(context, event.message)
                ModifyNoteEvent.NavigateBack -> navigationViewModel.navigateTo(Navigation.Back)
                ModifyNoteEvent.ShowMenu -> showMenu = true
                is ModifyNoteEvent.PerformSearch -> {
                    val sh = searchHelper ?: return@collectLatest
                    sh.performSearch(event.searchText)
                    searchMatchText = sh.getMatchIndexText()
                    showSearchNav = sh.hasMatches()
                    viewModel.action(ModifyNoteIntention.SearchActiveChanged(sh.hasMatches()))
                }
                ModifyNoteEvent.HideSearch -> {
                    searchHelper?.clearSearch()
                    searchMatchText = ""
                    showSearchNav = false
                }
                ModifyNoteEvent.ClearSearch -> {
                    searchHelper?.clearSearch()
                    searchMatchText = ""
                    showSearchNav = false
                    viewModel.action(ModifyNoteIntention.SearchActiveChanged(false))
                }
            }
        }
    }

    BackHandler { viewModel.action(ModifyNoteIntention.BackPressed) }

    DisplayModifyNoteScreen(
        viewData = viewModel.data,
        state = state,
        showMenu = showMenu,
        onMenuDismissed = { showMenu = false },
        searchMatchText = searchMatchText,
        showSearchNav = showSearchNav,
        actions = ModifyNoteActions(
            onUndo = { viewModel.action(ModifyNoteIntention.UndoContinuously) },
            onUndoStop = { viewModel.action(ModifyNoteIntention.UndoStop) },
            onRedo = { viewModel.action(ModifyNoteIntention.RedoContinuously) },
            onRedoStop = { viewModel.action(ModifyNoteIntention.RedoStop) },
            onSave = { viewModel.action(ModifyNoteIntention.SaveNote) },
            onMenuClick = { viewModel.action(ModifyNoteIntention.OpenMenu) },
            onSearch = { query ->
                val sh = searchHelper ?: return@ModifyNoteActions
                sh.performSearch(query)
                searchMatchText = sh.getMatchIndexText()
                val hasMatches = sh.hasMatches()
                if (!hasMatches) ToastHandler.toast(context, "No matches found")
                viewModel.action(ModifyNoteIntention.SearchActiveChanged(hasMatches))
                showSearchNav = hasMatches
            },
            onSearchNext = {
                searchHelper?.goToNextMatch()
                searchMatchText = searchHelper?.getMatchIndexText() ?: ""
            },
            onSearchPrev = {
                searchHelper?.goToPreviousMatch()
                searchMatchText = searchHelper?.getMatchIndexText() ?: ""
            },
            onCancelSearch = { viewModel.action(ModifyNoteIntention.HideSearch) },
            onClearSearch = { viewModel.action(ModifyNoteIntention.ClearSearch) },
            onRevealSearch = { viewModel.action(ModifyNoteIntention.RevealSearch) },
            onDelete = { viewModel.action(ModifyNoteIntention.RemoveNote(noteId, displayDialog = true)) },
            onTitleChanged = { viewModel.action(ModifyNoteIntention.TitleChanged(it)) },
            onContentChanged = { viewModel.action(ModifyNoteIntention.ContentChanged(it)) },
            onTitleFocused = { viewModel.action(ModifyNoteIntention.GotFocus(ViewFocus.TitleFocused)) },
            onContentFocused = { viewModel.action(ModifyNoteIntention.GotFocus(ViewFocus.ContentFocused)) },
            onTitleEditTextReady = { editText ->
                titleEditTextRef = editText
                val content = contentEditTextRef
                if (content != null && searchHelper == null) {
                    searchHelper = SearchHelper(context, editText, content) { matchText ->
                        searchMatchText = matchText
                        val hasMatches = matchText.isNotEmpty()
                        viewModel.action(ModifyNoteIntention.SearchActiveChanged(hasMatches))
                        showSearchNav = hasMatches
                    }
                }
            },
            onContentEditTextReady = { editText ->
                contentEditTextRef = editText
                val title = titleEditTextRef
                if (title != null && searchHelper == null) {
                    searchHelper = SearchHelper(context, title, editText) { matchText ->
                        searchMatchText = matchText
                        val hasMatches = matchText.isNotEmpty()
                        viewModel.action(ModifyNoteIntention.SearchActiveChanged(hasMatches))
                        showSearchNav = hasMatches
                    }
                }
            },
        ),
    )

    ModalsView(
        showDeleteModal = state.showDeleteDialog,
        onConfirmDelete = {
            viewModel.action(ModifyNoteIntention.DismissDeleteDialog)
            viewModel.action(ModifyNoteIntention.RemoveNote(noteId))
        },
        onDismissDelete = { viewModel.action(ModifyNoteIntention.DismissDeleteDialog) },
    )
}

@Composable
private fun DisplayModifyNoteScreen(
    viewData: ViewData,
    state: ModifyNoteUiState,
    showMenu: Boolean,
    onMenuDismissed: () -> Unit,
    searchMatchText: String,
    showSearchNav: Boolean,
    actions: ModifyNoteActions,
) {
    val context = LocalContext.current
    val bgDrawable = remember { ContextCompat.getDrawable(context, R.drawable.bg_notebook_dark) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                bgDrawable?.let {
                    it.setBounds(0, 0, size.width.toInt(), size.height.toInt())
                    it.draw(drawContext.canvas.nativeCanvas)
                }
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(top = 16.dp)
            .imePadding(),
    ) {
        if (state.isSearchBarVisible) {
            SearchBarSection(
                searchMatchText = searchMatchText,
                showSearchNav = showSearchNav,
                onSearch = actions.onSearch,
                onSearchNext = actions.onSearchNext,
                onSearchPrev = actions.onSearchPrev,
                onCancelSearch = actions.onCancelSearch,
                onClearSearch = actions.onClearSearch,
            )
        }

        NoteEditorSection(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 16.dp),
            viewData = viewData,
            onTitleChanged = actions.onTitleChanged,
            onContentChanged = actions.onContentChanged,
            onTitleFocused = actions.onTitleFocused,
            onContentFocused = actions.onContentFocused,
            onTitleEditTextReady = actions.onTitleEditTextReady,
            onContentEditTextReady = actions.onContentEditTextReady,
        )

        TimeBarSection(viewData = viewData)

        BottomBarSection(
            viewData = viewData,
            showMenu = showMenu,
            onMenuDismissed = onMenuDismissed,
            onSave = actions.onSave,
            onUndo = actions.onUndo,
            onUndoStop = actions.onUndoStop,
            onRedo = actions.onRedo,
            onRedoStop = actions.onRedoStop,
            onMenuClick = actions.onMenuClick,
            onRevealSearch = actions.onRevealSearch,
            onDelete = actions.onDelete,
        )
    }
}

private fun previewViewData() = ViewData(
    title = MutableLiveData("My note title"),
    content = MutableLiveData("Some content here..."),
    isSaveEnabled = MutableLiveData(true),
    canUndo = MutableLiveData(true),
    canRedo = MutableLiveData(false),
    modified = MutableLiveData("14.3.26, 10:30"),
    created = MutableLiveData("1.1.26, 9:00"),
)

private val noopActions = ModifyNoteActions(
    onUndo = {}, onUndoStop = {}, onRedo = {}, onRedoStop = {},
    onSave = {}, onMenuClick = {}, onSearch = {}, onSearchNext = {},
    onSearchPrev = {}, onCancelSearch = {}, onClearSearch = {},
    onRevealSearch = {}, onDelete = {},
    onTitleChanged = {}, onContentChanged = {},
    onTitleFocused = {}, onContentFocused = {},
    onTitleEditTextReady = {}, onContentEditTextReady = {},
)

@Preview(showBackground = true, name = "Modify note – editor")
@Composable
private fun DisplayModifyNoteEditorPreview() {
    MaterialTheme {
        DisplayModifyNoteScreen(
            viewData = previewViewData(),
            state = ModifyNoteUiState(),
            showMenu = false,
            onMenuDismissed = {},
            searchMatchText = "",
            showSearchNav = false,
            actions = noopActions,
        )
    }
}

@Preview(showBackground = true, name = "Modify note – search bar open")
@Composable
private fun DisplayModifyNoteSearchOpenPreview() {
    MaterialTheme {
        DisplayModifyNoteScreen(
            viewData = previewViewData(),
            state = ModifyNoteUiState(isSearchBarVisible = true),
            showMenu = false,
            onMenuDismissed = {},
            searchMatchText = "2/4",
            showSearchNav = true,
            actions = noopActions,
        )
    }
}
