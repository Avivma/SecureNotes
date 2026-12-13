package com.example.securenotes.features.modifynote.ui.screen

import android.Manifest
import android.content.pm.PackageManager
import android.widget.EditText
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.securenotes.R
import com.example.securenotes.features.modifynote.ui.ModifyNoteViewModel
import com.example.securenotes.features.modifynote.ui.components.ModalsView
import com.example.securenotes.features.modifynote.ui.components.NoteExtrasBar
import com.example.securenotes.features.modifynote.ui.components.NoteEditorSection
import com.example.securenotes.features.modifynote.ui.components.SearchBarSection
import com.example.securenotes.features.modifynote.ui.components.formatting.FormattingToolbarSection
import com.example.securenotes.features.modifynote.ui.components.formatting.RichFormattingPanel
import com.example.securenotes.features.modifynote.ui.editor.FormatAwareEditText
import com.example.securenotes.features.modifynote.ui.editor.FormattingController
import com.example.securenotes.features.modifynote.ui.editor.model.EditorSnapshot
import com.example.securenotes.features.modifynote.ui.editor.model.FormatAction
import com.example.securenotes.features.modifynote.ui.editor.model.FormattingActiveState
import com.example.securenotes.features.modifynote.ui.editor.model.InlineStyle
import com.example.securenotes.features.modifynote.ui.state.ModifyNoteEvent
import com.example.securenotes.features.modifynote.ui.state.ModifyNoteIntention
import com.example.securenotes.features.modifynote.ui.state.ModifyNoteUiState
import com.example.securenotes.features.modifynote.ui.utils.ModifyNoteViewsManager.ViewData
import com.example.securenotes.features.modifynote.ui.utils.ModifyNoteViewsManager.ViewFocus
import com.example.securenotes.features.recordings.domain.Recording
import com.example.securenotes.features.recordings.ui.KeepScreenOn
import com.example.securenotes.features.recordings.ui.RecordingsEvent
import com.example.securenotes.features.recordings.ui.RecordingsIntention
import com.example.securenotes.features.recordings.ui.RecordingsViewModel
import com.example.securenotes.features.recordings.ui.components.DeleteRecordingDialog
import com.example.securenotes.features.recordings.ui.components.InlineControls
import com.example.securenotes.features.recordings.ui.components.RecordingActions
import com.example.securenotes.features.recordings.ui.components.RecordingDialog
import com.example.securenotes.features.recordings.ui.components.RecordingRow
import com.example.securenotes.navigation.Navigation
import com.example.securenotes.features.modifynote.ui.components.FoldActions
import com.example.securenotes.features.modifynote.ui.components.FoldHeaderItem
import com.example.securenotes.features.modifynote.ui.components.FoldTitleDialog
import com.example.securenotes.features.modifynote.ui.editor.fold.FoldEdits
import com.example.securenotes.features.modifynote.ui.editor.fold.FoldHeader
import com.example.securenotes.shared.search.SearchHelper
import com.example.securenotes.shared.share.NOTHING_TO_SHARE
import com.example.securenotes.shared.share.NoteShare
import com.example.securenotes.shared.share.send
import com.example.securenotes.shared.ui.components.AppDropdownMenu
import com.example.securenotes.shared.ui.components.AppMenuDivider
import com.example.securenotes.shared.ui.components.AppMenuItem
import com.example.securenotes.shared.ui.locals.LocalNavigationViewModel
import com.example.securenotes.shared.ui.messagehandler.ToastHandler
import com.example.securenotes.shared.ui.theme.Nocturne
import com.example.securenotes.shared.utils.Consts
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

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
    /** Hands the note's text, as it is now on the screen, to another app. */
    val onShare: () -> Unit,
    val onDelete: () -> Unit,
    val onRecordings: () -> Unit,
    /** Opens the note's recordings and starts a new one right away. */
    val onRecord: () -> Unit,
    /** Records without leaving the note; the recording is then shown inside the text. */
    val onRecordIntoText: () -> Unit,
    /** Folds the selected text under a short line, which is asked for first. */
    val onFold: () -> Unit,
    /** Closes every folded part of the note. */
    val onFoldAll: () -> Unit,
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
    recordingsViewModel: RecordingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val recordingsState by recordingsViewModel.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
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
    var isRichPanelOpen by remember { mutableStateOf(false) }

    // ── Folded parts of the text ──
    // The short line that is being asked for: of a new fold, or of one that exists.
    var foldTitleRequest by remember { mutableStateOf<FoldTitleRequest?>(null) }
    val foldItem: @Composable (FoldHeader) -> Unit = { header ->
        FoldHeaderItem(
            header = header,
            actions = FoldActions(
                onToggle = { formattingController?.toggleFold(header.index) },
                onRename = {
                    foldTitleRequest = FoldTitleRequest.Rename(header.index, header.title, formattingController?.foldText(header.index).orEmpty())
                },
                onAiTitle = {
                    foldTitleRequest = FoldTitleRequest.Rename(
                        header.index, header.title, formattingController?.foldText(header.index).orEmpty(), startWithAi = true,
                    )
                },
                onUnfold = { formattingController?.unfold(header.index) },
                onDelete = {
                    formattingController?.deleteFold(header.index)
                    ToastHandler.toast(context, "Folded part deleted. Undo brings it back")
                },
            ),
        )
    }
    val startFold = {
        when (val candidate = formattingController?.foldCandidate()) {
            is FormattingController.FoldCandidate.Ready ->
                foldTitleRequest = FoldTitleRequest.New(candidate.start, candidate.end, candidate.firstWords, candidate.text)
            is FormattingController.FoldCandidate.Refused -> ToastHandler.toast(
                context,
                when (candidate.reason) {
                    FoldEdits.Refusal.NOTHING_SELECTED -> "Select the text to fold first"
                    FoldEdits.Refusal.TOUCHES_A_FOLD -> "A folded part cannot hold another folded part"
                },
            )
            null -> Unit
        }
    }

    // ── Recordings shown inside the text ──
    // A removal of recordings from the text that waits for the user's yes.
    var recordingRemoval by remember { mutableStateOf<RecordingRemoval?>(null) }
    // The handlers below are made once, with the editor; they read what is current through this.
    val currentRecordings by rememberUpdatedState(recordingsState.recordings)
    // The item of a recording placed in the text: the same item the recordings screens show.
    val recordingItem: @Composable (String) -> Unit = { uuid ->
        val recording = recordingsState.recordings.firstOrNull { it.uuid == uuid }
        if (recording == null) {
            RecordingNotAvailable()
        } else {
            RecordingRow(
                recording = recording,
                playback = recordingsState.playbackOf(recording),
                actions = RecordingActions(
                    onTogglePlay = { recordingsViewModel.action(RecordingsIntention.TogglePlay(recording)) },
                    onStop = { recordingsViewModel.action(RecordingsIntention.StopPlaying) },
                    onSeek = { recordingsViewModel.action(RecordingsIntention.Seek(recording, it)) },
                    // The item itself asks before it calls this; the line then leaves the text.
                    onDelete = { recordingsViewModel.action(RecordingsIntention.Delete(recording)) },
                    onSummarize = { recordingsViewModel.action(RecordingsIntention.Summarize(recording)) },
                    onTranscribe = { recordingsViewModel.action(RecordingsIntention.Transcribe(recording)) },
                ),
                background = Nocturne.surfaceContainerHigh,
                texts = recordingsState.texts[recording.id],
                aiTask = recordingsState.aiTasks[recording.id],
                inline = InlineControls(
                    state = recording.inlineState,
                    onChange = { recordingsViewModel.action(RecordingsIntention.SetInlineState(recording, it)) },
                ),
            )
        }
    }
    // A recording that was deleted (here, or in the recordings screen while this
    // screen was not shown) leaves the text too.
    LaunchedEffect(recordingsState.deletedRecordingUuids, formattingController) {
        val deleted = recordingsState.deletedRecordingUuids
        if (deleted.isNotEmpty()) formattingController?.removeRecordings(deleted)
    }
    LaunchedEffect(Unit) {
        recordingsViewModel.event.collect { event ->
            when (event) {
                is RecordingsEvent.ShowMessage -> ToastHandler.toast(context, event.message)
                is RecordingsEvent.PlaceInText ->
                    formattingController?.perform(FormatAction.InsertRecording(event.recordingUuid))
            }
        }
    }
    KeepScreenOn(enabled = recordingsState.isRecording)

    LaunchedEffect(noteId) {
        viewModel.action(ModifyNoteIntention.Init(noteId, searchText))
    }

    // The recordings count follows the note's id, which a new note gets with its first save.
    LaunchedEffect(state.noteId) {
        recordingsViewModel.action(RecordingsIntention.ShowNote(state.noteId))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                // The microphone and the speaker are let go; a running recording is kept.
                recordingsViewModel.action(RecordingsIntention.StopEverything)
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
                    // What is found inside a closed folded part has to be seen.
                    formattingController?.openFoldsContaining(event.searchText)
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

    fun hideKeyboard() {
        val imm = context.getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
        val view = (context as? android.app.Activity)?.currentFocus
        if (view != null) imm.hideSoftInputFromWindow(view.windowToken, 0)
    }

    fun openRecordings() {
        // One recording at a time: the one running for the text is finished first.
        if (recordingsState.isRecording) return
        recordingsViewModel.action(RecordingsIntention.StopEverything)
        // A new note is saved first, so there is a note for the recordings to belong to.
        scope.launch {
            val savedId = viewModel.ensureNoteSaved()
            if (savedId != Consts.NO_ID) {
                // Otherwise the keyboard stays up and covers the Record button.
                hideKeyboard()
                disableEditTexts()
                // A recording made here since the note was opened is lit up there, once.
                val newUuid = recordingsState.newRecordingUuid.orEmpty()
                recordingsViewModel.action(RecordingsIntention.NewRecordingShown)
                navigationViewModel.navigateTo(Navigation.ToNoteRecordings(savedId, highlightUuid = newUuid))
            }
        }
    }

    fun startRecordingIntoText() {
        // A new note is saved first, so there is a note for the recording to belong to.
        scope.launch {
            val savedId = viewModel.ensureNoteSaved()
            if (savedId != Consts.NO_ID) {
                recordingsViewModel.action(RecordingsIntention.StartRecording(savedId, placeInText = true))
            }
        }
    }
    val askForMicrophone = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startRecordingIntoText() else ToastHandler.toast(context, "Recording needs the microphone permission")
    }
    val recordIntoText = {
        val isGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (isGranted) startRecordingIntoText() else askForMicrophone.launch(Manifest.permission.RECORD_AUDIO)
    }

    // The mic at the top: the same window opens over the note, and the recording goes to the
    // note's recordings, not into the text.
    fun startRecordingForNote() {
        if (recordingsState.isRecording) return
        recordingsViewModel.action(RecordingsIntention.StopEverything)
        scope.launch {
            val savedId = viewModel.ensureNoteSaved()
            if (savedId != Consts.NO_ID) {
                hideKeyboard()
                recordingsViewModel.action(RecordingsIntention.StartRecording(savedId))
            }
        }
    }
    val askForMicrophoneForNote = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startRecordingForNote() else ToastHandler.toast(context, "Recording needs the microphone permission")
    }
    val recordForNote = {
        val isGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (isGranted) startRecordingForNote() else askForMicrophoneForNote.launch(Manifest.permission.RECORD_AUDIO)
    }

    // Back, in order: closes the style panel, then the keyboard (Android does that one), then leaves the note.
    val currentIsRichPanelOpen by rememberUpdatedState(isRichPanelOpen)
    LaunchedEffect(contentEditTextRef) {
        // While the keyboard is up Back goes to it first, so the text box is asked before.
        contentEditTextRef?.isBackWanted = { currentIsRichPanelOpen }
        contentEditTextRef?.onBackBeforeKeyboard = {
            val wasOpen = currentIsRichPanelOpen
            if (wasOpen) isRichPanelOpen = false
            wasOpen
        }
    }
    BackHandler {
        if (isRichPanelOpen) {
            isRichPanelOpen = false
        } else if (isSearchVisible) {
            viewModel.action(ModifyNoteIntention.HideSearch)
        } else {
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
        isNewNote = noteId == Consts.NO_ID,
        showMenu = showMenu,
        onMenuDismissed = { showMenu = false },
        searchMatchText = searchMatchText,
        showSearchNav = showSearchNav,
        initialSearchQuery = activeSearchQuery,
        showFormattingToolbar = contentFocused,
        formattingActiveState = activeFormattingState,
        isRichPanelOpen = isRichPanelOpen,
        recordingsCount = recordingsState.recordings.size,
        newRecordingUuid = recordingsState.newRecordingUuid,
        onFormatAction = { action -> formattingController?.perform(action) },
        recordingItem = recordingItem,
        onRecordingItemHeight = { uuid, heightPx -> formattingController?.setRecordingLineHeight(uuid, heightPx) },
        foldItem = foldItem,
        onFoldItemHeight = { title, heightPx -> formattingController?.setFoldLineHeight(title, heightPx) },
        onRichPanelOpenChange = { isRichPanelOpen = it },
        actions = ModifyNoteActions(
            onBack = {
                    val imm = context.getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
                val view = (context as? android.app.Activity)?.currentFocus
                if (view != null) imm.hideSoftInputFromWindow(view.windowToken, 0)
                disableEditTexts()
                viewModel.action(ModifyNoteIntention.BackPressed)
            },
            onUndo = {
                    viewModel.action(ModifyNoteIntention.UndoContinuously)
            },
            onUndoStop = { viewModel.action(ModifyNoteIntention.UndoStop) },
            onRedo = {
                    viewModel.action(ModifyNoteIntention.RedoContinuously)
            },
            onRedoStop = { viewModel.action(ModifyNoteIntention.RedoStop) },
            onSave = {
                    viewModel.action(ModifyNoteIntention.SaveNote)
            },
            onMenuClick = { viewModel.action(ModifyNoteIntention.OpenMenu) },
            onSearch = { query ->
                val sh = searchHelper ?: return@ModifyNoteActions
                formattingController?.openFoldsContaining(query)
                sh.performSearch(query)
                searchMatchText = sh.getMatchIndexText()
                val hasMatches = sh.hasMatches()
                if (!hasMatches) ToastHandler.toast(context, "No matches found")
                viewModel.action(ModifyNoteIntention.SearchActiveChanged(hasMatches))
                showSearchNav = hasMatches
            },
            // A result inside a folded part that was closed meanwhile opens it again.
            onSearchNext = {
                searchHelper?.goToNextMatch { formattingController?.openFoldAt(it) }
                searchMatchText = searchHelper?.getMatchIndexText() ?: ""
            },
            onSearchPrev = {
                searchHelper?.goToPreviousMatch { formattingController?.openFoldAt(it) }
                searchMatchText = searchHelper?.getMatchIndexText() ?: ""
            },
            onCancelSearch = { viewModel.action(ModifyNoteIntention.HideSearch) },
            onClearSearch = { viewModel.action(ModifyNoteIntention.ClearSearch) },
            onRevealSearch = { viewModel.action(ModifyNoteIntention.RevealSearch) },
            onShare = {
                val share = NoteShare.of(
                    title = viewModel.data.title.value.orEmpty(),
                    text = viewModel.data.content.value?.text.orEmpty(),
                )
                if (share == null) ToastHandler.toast(context, NOTHING_TO_SHARE) else context.send(share)
            },
            onDelete = { viewModel.action(ModifyNoteIntention.RemoveNote(noteId, displayDialog = true)) },
            onRecordings = { openRecordings() },
            onRecord = recordForNote,
            onRecordIntoText = recordIntoText,
            onFold = startFold,
            onFoldAll = { formattingController?.foldAll() },
            onTitleChanged = { viewModel.action(ModifyNoteIntention.TitleChanged(it)) },
            onTitleFocused = {
                contentFocused = false
                isRichPanelOpen = false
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
                        onRecordingRemovalRequested = { uuids, proceed ->
                            // Only a recording that exists is asked about; a line whose
                            // recording is gone already just leaves the text.
                            val recordings = currentRecordings.filter { it.uuid in uuids }
                            if (recordings.isEmpty()) proceed() else recordingRemoval = RecordingRemoval(recordings, proceed)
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

    // The same window as in the recordings screens. Stop saves the recording (and places it in the text if it
    // was started from the toolbar); the X and Back throw it away.
    if (recordingsState.isRecording) {
        RecordingDialog(
            elapsedMs = recordingsState.recordingElapsedMs,
            isPaused = recordingsState.isRecordingPaused,
            onTogglePause = { recordingsViewModel.action(RecordingsIntention.ToggleRecordingPause) },
            onStop = { recordingsViewModel.action(RecordingsIntention.StopRecording) },
            onCancel = { recordingsViewModel.action(RecordingsIntention.DiscardRecording) },
        )
    }

    foldTitleRequest?.let { request ->
        FoldTitleDialog(
            initialTitle = request.title,
            firstWords = request.firstWords,
            textToTitle = request.text,
            isRename = request is FoldTitleRequest.Rename,
            startWithAi = request.startWithAi,
            onConfirm = { title ->
                foldTitleRequest = null
                when (request) {
                    is FoldTitleRequest.New -> formattingController?.fold(request.start, request.end, title)
                    is FoldTitleRequest.Rename -> formattingController?.renameFold(request.index, title)
                }
            },
            onDismiss = { foldTitleRequest = null },
        )
    }

    // Taking a recording out of the text deletes it in full, so it is asked first.
    recordingRemoval?.let { removal ->
        DeleteRecordingDialog(
            onConfirm = {
                recordingRemoval = null
                removal.proceed()
                removal.recordings.forEach { recordingsViewModel.action(RecordingsIntention.Delete(it)) }
            },
            onDismiss = { recordingRemoval = null },
        )
    }
}

/** Stands in the text where a recording was placed that is not on the phone (deleted, or not restored yet). */
@Composable
private fun RecordingNotAvailable() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Nocturne.surfaceContainerHigh, RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text("Recording not available", color = Nocturne.onSurfaceVariant, fontSize = 14.sp)
    }
}

/** A short line that is being asked for. [text] is what it stands for (it goes to the AI service only if the user says so). */
private sealed interface FoldTitleRequest {
    val title: String
    val firstWords: String
    val text: String
    val startWithAi: Boolean

    /** For `[start, end)` of the note's text, which is about to be folded. */
    data class New(val start: Int, val end: Int, override val firstWords: String, override val text: String) : FoldTitleRequest {
        override val title: String get() = firstWords
        override val startWithAi: Boolean get() = false
    }

    /** For the fold at this place among the note's folds. */
    data class Rename(
        val index: Int,
        override val title: String,
        override val text: String,
        override val startWithAi: Boolean = false,
    ) : FoldTitleRequest {
        override val firstWords: String get() = com.example.securenotes.shared.data.richtext.FoldToken.firstWords(text).ifEmpty { title }
    }
}

/** Recordings the user is removing from the text, and the edit that removes their lines. */
private class RecordingRemoval(val recordings: List<Recording>, val proceed: () -> Unit)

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
    isRichPanelOpen: Boolean,
    recordingsCount: Int,
    onFormatAction: (FormatAction) -> Unit,
    onRichPanelOpenChange: (Boolean) -> Unit,
    actions: ModifyNoteActions,
    recordingItem: @Composable (uuid: String) -> Unit = {},
    onRecordingItemHeight: (uuid: String, heightPx: Int) -> Unit = { _, _ -> },
    foldItem: @Composable (FoldHeader) -> Unit = {},
    onFoldItemHeight: (title: String, heightPx: Int) -> Unit = { _, _ -> },
    isNewNote: Boolean = false,
    /** A recording made with the mic at the top since the note was opened; the chip lights up for it. */
    newRecordingUuid: String? = null,
) {
    val isSaveEnabled by viewData.isSaveEnabled.observeAsState(false)
    val canUndo by viewData.canUndo.observeAsState(false)
    val canRedo by viewData.canRedo.observeAsState(false)
    val modifiedText by viewData.modified.observeAsState("")
    val createdText by viewData.created.observeAsState("")
    var showAboutDialog by remember { mutableStateOf(false) }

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

            // Voice recordings of this note
            IconButton(onClick = actions.onRecord) {
                Icon(
                    painter = painterResource(R.drawable.ic_mic),
                    contentDescription = "Record",
                    tint = Nocturne.onSurfaceVariant,
                )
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
                AppDropdownMenu(isOpen = showMenu, onDismiss = onMenuDismissed) {
                    AppMenuItem(
                        "Search",
                        rememberVectorPainter(Icons.Default.Search),
                        onMenuDismissed,
                        onClick = actions.onRevealSearch,
                    )
                    // Only when the note has a folded part.
                    if (formattingActiveState.hasFolds) {
                        AppMenuItem("Fold all", painterResource(R.drawable.ic_fold), onMenuDismissed, onClick = actions.onFoldAll)
                    }
                    AppMenuItem(
                        "Share",
                        rememberVectorPainter(Icons.Default.Share),
                        onMenuDismissed,
                        onClick = actions.onShare,
                    )
                    AppMenuItem("About", rememberVectorPainter(Icons.Default.Info), onMenuDismissed) {
                        showAboutDialog = true
                    }
                    // Set apart: it is the only action that loses something.
                    AppMenuDivider()
                    AppMenuItem(
                        "Delete",
                        rememberVectorPainter(Icons.Default.Delete),
                        onMenuDismissed,
                        Nocturne.error,
                        onClick = actions.onDelete,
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

        // What hangs on the note besides its text: its voice recordings
        NoteExtrasBar(
            recordingsCount = recordingsCount,
            newRecordingUuid = newRecordingUuid,
            onRecordingsClick = actions.onRecordings,
        )

        // Editor
        // The text stands 20dp from the screen's sides: 8dp here, the rest inside the section.
        NoteEditorSection(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp),
            viewData = viewData,
            onTitleChanged = actions.onTitleChanged,
            onTitleFocused = actions.onTitleFocused,
            onContentFocused = actions.onContentFocused,
            onTitleEditTextReady = actions.onTitleEditTextReady,
            onContentEditTextReady = actions.onContentEditTextReady,
            recordingItem = recordingItem,
            onRecordingItemHeight = onRecordingItemHeight,
            foldItem = foldItem,
            onFoldItemHeight = onFoldItemHeight,
            isNewNote = isNewNote,
        )

        // Formatting UI — shown only while the content editor has focus. It sits
        // inside the imePadding column, so it docks just above the keyboard.
        if (showFormattingToolbar) {
            if (isRichPanelOpen) {
                RichFormattingPanel(
                    activeState = formattingActiveState,
                    onAction = { action ->
                        onFormatAction(action)
                        onRichPanelOpenChange(false)
                    },
                )
            }
            FormattingToolbarSection(
                activeState = formattingActiveState,
                isRichPanelOpen = isRichPanelOpen,
                onAction = onFormatAction,
                onRichPanelOpenChange = onRichPanelOpenChange,
                onRecord = actions.onRecordIntoText,
                onFold = actions.onFold,
            )
        }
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
    onRevealSearch = {}, onShare = {}, onDelete = {},
    onRecordings = {}, onRecord = {},
    onRecordIntoText = {}, onFold = {}, onFoldAll = {},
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
            formattingActiveState = FormattingActiveState(inlineStyles = setOf(InlineStyle.BOLD)),
            isRichPanelOpen = true,
            recordingsCount = 2,
            onFormatAction = {},
            onRichPanelOpenChange = {},
            actions = noopActions,
        )
    }
}
