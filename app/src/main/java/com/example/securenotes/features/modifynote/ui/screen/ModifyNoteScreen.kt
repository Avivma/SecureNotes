package com.example.securenotes.features.modifynote.ui.screen

import android.widget.EditText
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.securenotes.R
import com.example.securenotes.features.modifynote.ui.ModifyNoteViewModel
import com.example.securenotes.features.modifynote.ui.components.FormatAwareEditText
import com.example.securenotes.features.modifynote.ui.components.FormattingMoreModal
import com.example.securenotes.features.modifynote.ui.components.FormattingToolbarSection
import com.example.securenotes.features.modifynote.ui.components.ModalsView
import com.example.securenotes.features.modifynote.ui.components.NoteEditorSection
import com.example.securenotes.features.modifynote.ui.components.SearchBarSection
import com.example.securenotes.features.modifynote.ui.state.ModifyNoteEvent
import com.example.securenotes.features.modifynote.ui.state.ModifyNoteIntention
import com.example.securenotes.features.modifynote.ui.state.ModifyNoteUiState
import com.example.securenotes.features.modifynote.ui.utils.EditorSnapshot
import com.example.securenotes.features.modifynote.ui.utils.FormattingActiveState
import com.example.securenotes.features.modifynote.ui.utils.FormattingController
import com.example.securenotes.features.modifynote.ui.utils.ModifyNoteViewsManager.ViewData
import com.example.securenotes.features.modifynote.ui.utils.ModifyNoteViewsManager.ViewFocus
import com.example.securenotes.navigation.Navigation
import com.example.securenotes.shared.search.SearchHelper
import com.example.securenotes.shared.ui.locals.LocalNavigationViewModel
import com.example.securenotes.shared.ui.messagehandler.ToastHandler
import com.example.securenotes.shared.ui.theme.Nocturne
import kotlinx.coroutines.flow.collectLatest

data class ModifyNoteActions(
    val onBack: () -> Unit,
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
    val onTitleFocused: () -> Unit,
    val onContentFocused: () -> Unit,
    val onTitleEditTextReady: (EditText) -> Unit,
    val onContentEditTextReady: (FormatAwareEditText) -> Unit,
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
    // Tracks the active search query. Initialized from the navigation param
    // but reset to "" when the user clears or hides search. Reopening search
    // after a clear starts fresh.
    var activeSearchQuery by remember { mutableStateOf(searchText) }

    var titleEditTextRef by remember { mutableStateOf<EditText?>(null) }
    var contentEditTextRef by remember { mutableStateOf<FormatAwareEditText?>(null) }
    var searchHelper by remember { mutableStateOf<SearchHelper?>(null) }
    var formattingController by remember { mutableStateOf<FormattingController?>(null) }
    var activeFormattingState by remember { mutableStateOf(FormattingActiveState()) }
    var contentFocused by remember { mutableStateOf(false) }
    var showMoreModal by remember { mutableStateOf(false) }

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

    // Detach the controller's TextWatcher when the screen leaves composition
    // so the Handler doesn't outlive the editor. Keyed on Unit (not the
    // controller) so it doesn't tear down + recreate when the controller is
    // first assigned mid-composition — that re-keying would invoke onDispose
    // on the freshly-attached controller, killing the watcher before any
    // typing reaches it (breaks save/undo/redo for content edits).
    DisposableEffect(Unit) {
        onDispose { formattingController?.detach() }
    }

    LaunchedEffect(Unit) {
        viewModel.event.collectLatest { event ->
            when (event) {
                is ModifyNoteEvent.ApplyContentSnapshot -> {
                    formattingController?.applySnapshot(event.snapshot)
                }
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
                    activeSearchQuery = ""
                }
                ModifyNoteEvent.ClearSearch -> {
                    searchHelper?.clearSearch()
                    searchMatchText = ""
                    showSearchNav = false
                    activeSearchQuery = ""
                    viewModel.action(ModifyNoteIntention.SearchActiveChanged(false))
                }
            }
        }
    }

    val isSearchVisible = state.isSearchBarVisible

    // Disables all EditTexts so they can't capture focus during exit animation
    fun disableEditTexts() {
        titleEditTextRef?.isFocusableInTouchMode = false
        contentEditTextRef?.isFocusableInTouchMode = false
    }

    BackHandler {
        if (isSearchVisible) {
            viewModel.action(ModifyNoteIntention.HideSearch)
        } else {
            formattingController?.flushPendingCaptures()
            val imm = context.getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
            val view = (context as? android.app.Activity)?.currentFocus
            if (view != null) imm.hideSoftInputFromWindow(view.windowToken, 0)
            disableEditTexts()
            viewModel.action(ModifyNoteIntention.BackPressed)
        }
    }

    DisplayModifyNoteScreen(
        viewData = viewModel.data,
        state = state,
        showMenu = showMenu,
        onMenuDismissed = { showMenu = false },
        searchMatchText = searchMatchText,
        showSearchNav = showSearchNav,
        initialSearchQuery = activeSearchQuery,
        showFormattingToolbar = contentFocused,
        formattingActiveState = activeFormattingState,
        showMoreModal = showMoreModal,
        onMoreModalDismiss = { showMoreModal = false },
        onToggleBold = { formattingController?.toggleBold() },
        onToggleItalic = { formattingController?.toggleItalic() },
        onToggleUnderline = { formattingController?.toggleUnderline() },
        onToggleStrikethrough = { formattingController?.toggleStrikethrough() },
        onToggleH1 = { formattingController?.toggleH1() },
        onToggleH2 = { formattingController?.toggleH2() },
        onToggleBullet = { formattingController?.toggleBulletList() },
        onToggleNumbered = { formattingController?.toggleOrderedList() },
        onColorClick = { showMoreModal = true },
        onColorSelected = { argb -> formattingController?.applyColor(argb) },
        onClearFormatting = { formattingController?.clearFormatting() },
        onMoreClick = { showMoreModal = true },
        actions = ModifyNoteActions(
            onBack = {
                formattingController?.flushPendingCaptures()
                val imm = context.getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
                val view = (context as? android.app.Activity)?.currentFocus
                if (view != null) imm.hideSoftInputFromWindow(view.windowToken, 0)
                disableEditTexts()
                viewModel.action(ModifyNoteIntention.BackPressed)
            },
            onUndo = {
                formattingController?.flushPendingCaptures()
                viewModel.action(ModifyNoteIntention.UndoContinuously)
            },
            onUndoStop = { viewModel.action(ModifyNoteIntention.UndoStop) },
            onRedo = {
                formattingController?.flushPendingCaptures()
                viewModel.action(ModifyNoteIntention.RedoContinuously)
            },
            onRedoStop = { viewModel.action(ModifyNoteIntention.RedoStop) },
            onSave = {
                formattingController?.flushPendingCaptures()
                viewModel.action(ModifyNoteIntention.SaveNote)
            },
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
            onTitleFocused = {
                contentFocused = false
                viewModel.action(ModifyNoteIntention.GotFocus(ViewFocus.TitleFocused))
            },
            onContentFocused = {
                contentFocused = true
                viewModel.action(ModifyNoteIntention.GotFocus(ViewFocus.ContentFocused))
            },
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
                // Instantiate + attach the formatting controller exactly once
                // for this EditText. The controller pushes captured snapshots
                // into the VM via ContentChanged and active-state into local
                // state for toolbar highlighting.
                if (formattingController == null) {
                    val controller = FormattingController(
                        editText = editText,
                        onSnapshotCaptured = { snapshot, oldCursorAnchor ->
                            viewModel.updateContentNow(snapshot, oldCursorAnchor)
                        },
                        onActiveStateChanged = { state ->
                            activeFormattingState = state
                        },
                    )
                    controller.attach()
                    formattingController = controller
                    // Apply the initial snapshot if already loaded by the VM.
                    val initial = viewModel.data.content.value
                    if (initial != null) controller.applySnapshot(initial)
                }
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
    initialSearchQuery: String,
    showFormattingToolbar: Boolean,
    formattingActiveState: FormattingActiveState,
    showMoreModal: Boolean,
    onMoreModalDismiss: () -> Unit,
    onToggleBold: () -> Unit,
    onToggleItalic: () -> Unit,
    onToggleUnderline: () -> Unit,
    onToggleStrikethrough: () -> Unit,
    onToggleH1: () -> Unit,
    onToggleH2: () -> Unit,
    onToggleBullet: () -> Unit,
    onToggleNumbered: () -> Unit,
    onColorClick: () -> Unit,
    onColorSelected: (Int?) -> Unit,
    onClearFormatting: () -> Unit,
    onMoreClick: () -> Unit,
    actions: ModifyNoteActions,
) {
    val isSaveEnabled by viewData.isSaveEnabled.observeAsState(false)
    val canUndo by viewData.canUndo.observeAsState(false)
    val canRedo by viewData.canRedo.observeAsState(false)
    val modifiedText by viewData.modified.observeAsState("")
    val createdText by viewData.created.observeAsState("")
    var showAboutDialog by remember { mutableStateOf(false) }
    var driveConnected by remember { mutableStateOf(false) }
    var showDriveDialog by remember { mutableStateOf(false) }

    val showUndoRedo = canUndo || canRedo

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Nocturne.surface)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        // Top app bar: back, title, undo/redo, save, menu
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = actions.onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Nocturne.primary)
            }
            Text(
                text = if (driveConnected) "Drive Connected" else "Not Connected",
                color = if (driveConnected) Nocturne.primary else Nocturne.onSurfaceVariant,
                fontSize = 18.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                letterSpacing = (-0.5).sp,
                modifier = if (!driveConnected) Modifier.pointerInput(Unit) {
                    detectTapGestures { showDriveDialog = true }
                } else Modifier,
            )
            Spacer(Modifier.weight(1f))

            // Undo / Redo (conditionally visible)
            AnimatedVisibility(visible = showUndoRedo, enter = fadeIn(), exit = fadeOut()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .pointerInput(canUndo) {
                                if (!canUndo) return@pointerInput
                                detectTapGestures(
                                    onPress = {
                                        actions.onUndo()
                                        tryAwaitRelease()
                                        actions.onUndoStop()
                                    },
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_undo),
                            contentDescription = "Undo",
                            tint = if (canUndo) Nocturne.onSurfaceVariant else Nocturne.outline.copy(alpha = 0.3f),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .pointerInput(canRedo) {
                                if (!canRedo) return@pointerInput
                                detectTapGestures(
                                    onPress = {
                                        actions.onRedo()
                                        tryAwaitRelease()
                                        actions.onRedoStop()
                                    },
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_redo),
                            contentDescription = "Redo",
                            tint = if (canRedo) Nocturne.onSurfaceVariant else Nocturne.outline.copy(alpha = 0.3f),
                        )
                    }
                }
            }

            // Save
            IconButton(
                onClick = actions.onSave,
                enabled = isSaveEnabled,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_save),
                    contentDescription = "Save",
                    tint = if (isSaveEnabled) Nocturne.onSurfaceVariant else Nocturne.outline.copy(alpha = 0.3f),
                )
            }

            // Menu
            Box {
                IconButton(onClick = actions.onMenuClick) {
                    Icon(Icons.Default.MoreVert, contentDescription = "More options", tint = Nocturne.primary)
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = onMenuDismissed,
                ) {
                    DropdownMenuItem(
                        text = { Text("Search") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        onClick = {
                            onMenuDismissed()
                            actions.onRevealSearch()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Delete") },
                        leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                        onClick = {
                            onMenuDismissed()
                            actions.onDelete()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("About") },
                        leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
                        onClick = {
                            onMenuDismissed()
                            showAboutDialog = true
                        },
                    )
                }
            }
        }

        // Search bar (when visible)
        if (state.isSearchBarVisible) {
            SearchBarSection(
                searchMatchText = searchMatchText,
                showSearchNav = showSearchNav,
                initialQuery = initialSearchQuery,
                onSearch = actions.onSearch,
                onSearchNext = actions.onSearchNext,
                onSearchPrev = actions.onSearchPrev,
                onCancelSearch = actions.onCancelSearch,
                onClearSearch = actions.onClearSearch,
            )
        }

        // Editor
        NoteEditorSection(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 20.dp),
            viewData = viewData,
            onTitleChanged = actions.onTitleChanged,
            onTitleFocused = actions.onTitleFocused,
            onContentFocused = actions.onContentFocused,
            onTitleEditTextReady = actions.onTitleEditTextReady,
            onContentEditTextReady = actions.onContentEditTextReady,
        )

        // Formatting toolbar — visible only when content editor has focus.
        // Sits inside the imePadding column so it docks just above the keyboard.
        if (showFormattingToolbar) {
            FormattingToolbarSection(
                activeState = formattingActiveState,
                onBoldClick = onToggleBold,
                onItalicClick = onToggleItalic,
                onUnderlineClick = onToggleUnderline,
                onStrikethroughClick = onToggleStrikethrough,
                onH1Click = onToggleH1,
                onH2Click = onToggleH2,
                onBulletClick = onToggleBullet,
                onNumberedClick = onToggleNumbered,
                onColorClick = onColorClick,
                onMoreClick = onMoreClick,
            )
        }
    }

    // Formatting "more" modal (color picker + clear formatting)
    if (showMoreModal) {
        FormattingMoreModal(
            currentColor = formattingActiveState.color,
            onColorSelected = onColorSelected,
            onClearFormatting = onClearFormatting,
            onDismiss = onMoreModalDismiss,
        )
    }

    // About dialog
    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            containerColor = Nocturne.surfaceContainerHigh,
            title = {
                Text("About this note", color = Nocturne.onSurface)
            },
            text = {
                Column {
                    if (modifiedText.isNotEmpty()) {
                        Text("Last modified: $modifiedText", color = Nocturne.onSurfaceVariant, fontSize = 14.sp)
                        Spacer(Modifier.height(8.dp))
                    }
                    if (createdText.isNotEmpty()) {
                        Text("Created: $createdText", color = Nocturne.onSurfaceVariant, fontSize = 14.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) {
                    Text("Close", color = Nocturne.primary)
                }
            },
        )
    }

    // Drive connection dialog
    if (showDriveDialog) {
        AlertDialog(
            onDismissRequest = { showDriveDialog = false },
            containerColor = Nocturne.surfaceContainerHigh,
            title = {
                Text("Google Drive", color = Nocturne.onSurface)
            },
            text = {
                Text("Connecting to Drive...", color = Nocturne.onSurfaceVariant, fontSize = 14.sp)
            },
            dismissButton = {
                TextButton(onClick = { showDriveDialog = false }) {
                    Text("Cancel", color = Nocturne.onSurfaceVariant)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    driveConnected = true
                    showDriveDialog = false
                }) {
                    Text("OK", color = Nocturne.primary)
                }
            },
        )
    }
}

private fun previewViewData() = ViewData(
    title = MutableLiveData("The Architecture of Midnight Silence"),
    content = MutableLiveData(EditorSnapshot(text = "In the deep hours of the night...")),
    isSaveEnabled = MutableLiveData(true),
    canUndo = MutableLiveData(true),
    canRedo = MutableLiveData(false),
    modified = MutableLiveData("2 hours ago"),
    created = MutableLiveData("1.1.26, 9:00"),
)

private val noopActions = ModifyNoteActions(
    onBack = {}, onUndo = {}, onUndoStop = {}, onRedo = {}, onRedoStop = {},
    onSave = {}, onMenuClick = {}, onSearch = {}, onSearchNext = {},
    onSearchPrev = {}, onCancelSearch = {}, onClearSearch = {},
    onRevealSearch = {}, onDelete = {},
    onTitleChanged = {},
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
            initialSearchQuery = "",
            showFormattingToolbar = true,
            formattingActiveState = FormattingActiveState(bold = true),
            showMoreModal = false,
            onMoreModalDismiss = {},
            onToggleBold = {},
            onToggleItalic = {},
            onToggleUnderline = {},
            onToggleStrikethrough = {},
            onToggleH1 = {},
            onToggleH2 = {},
            onToggleBullet = {},
            onToggleNumbered = {},
            onColorClick = {},
            onColorSelected = {},
            onClearFormatting = {},
            onMoreClick = {},
            actions = noopActions,
        )
    }
}
