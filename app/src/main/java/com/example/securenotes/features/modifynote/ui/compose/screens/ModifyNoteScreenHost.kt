package com.example.securenotes.features.modifynote.ui.compose.screens

import android.widget.EditText
import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.securenotes.features.modifynote.ui.ModifyNoteViewModel
import com.example.securenotes.features.modifynote.ui.state.ModifyNoteEvent
import com.example.securenotes.features.modifynote.ui.state.ModifyNoteIntention
import com.example.securenotes.navigation.Navigation
import com.example.securenotes.shared.search.SearchHelper
import com.example.securenotes.shared.ui.locals.LocalNavigationViewModel
import com.example.securenotes.shared.ui.messagehandler.ToastHandler
import kotlinx.coroutines.flow.collectLatest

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

    if (state.showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { viewModel.action(ModifyNoteIntention.DismissDeleteDialog) },
            title = { Text("Delete Note") },
            text = { Text("Are you sure you want to delete this note?") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.action(ModifyNoteIntention.DismissDeleteDialog)
                    viewModel.action(ModifyNoteIntention.RemoveNote(noteId))
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.action(ModifyNoteIntention.DismissDeleteDialog) }) {
                    Text("Cancel")
                }
            }
        )
    }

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
            onTitleFocused = { viewModel.action(ModifyNoteIntention.GotFocus(com.example.securenotes.features.modifynote.ui.utils.ModifyNoteViewsManager.ViewFocus.TitleFocused)) },
            onContentFocused = { viewModel.action(ModifyNoteIntention.GotFocus(com.example.securenotes.features.modifynote.ui.utils.ModifyNoteViewsManager.ViewFocus.ContentFocused)) },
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
        )
    )
}
