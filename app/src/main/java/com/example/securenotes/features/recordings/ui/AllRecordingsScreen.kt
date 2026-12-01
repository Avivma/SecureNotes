package com.example.securenotes.features.recordings.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.securenotes.features.recordings.domain.NoteRecordings
import com.example.securenotes.features.recordings.domain.Recording
import com.example.securenotes.features.recordings.ui.components.NO_NOTE_LABEL
import com.example.securenotes.features.recordings.ui.components.RecordingActions
import com.example.securenotes.features.recordings.ui.components.RecordingDialog
import com.example.securenotes.features.recordings.ui.components.RecordingRow
import com.example.securenotes.features.recordings.ui.components.noRecordingActions
import com.example.securenotes.navigation.Navigation
import com.example.securenotes.shared.ui.components.CircularLoader
import com.example.securenotes.shared.ui.locals.LocalNavigationViewModel
import com.example.securenotes.shared.ui.messagehandler.ToastHandler
import com.example.securenotes.shared.ui.theme.Nocturne
import java.io.File

/**
 * The Recordings tab: every note that has voice recordings, with them, and
 * the recordings that belong to no note. A recording can be played and deleted
 * here; a tap on a note's frame opens the note. The home screen's microphone
 * button ([isRecordRequested]) makes a recording and lets the user pick the
 * note it belongs to while it runs.
 */
@Composable
fun AllRecordingsScreen(
    /** The home screen's microphone button was tapped; [onRecordHandled] takes the request back. */
    isRecordRequested: Boolean = false,
    onRecordHandled: () -> Unit = {},
    viewModel: RecordingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val navigationViewModel = LocalNavigationViewModel.current

    LaunchedEffect(Unit) {
        viewModel.action(RecordingsIntention.ShowAllNotes)
    }
    LaunchedEffect(Unit) {
        viewModel.event.collect { event ->
            if (event is RecordingsEvent.ShowMessage) ToastHandler.toast(context, event.message)
        }
    }
    val actionsOf: (Recording) -> RecordingActions = { recording ->
        RecordingActions(
            onTogglePlay = { viewModel.action(RecordingsIntention.TogglePlay(recording)) },
            onStop = { viewModel.action(RecordingsIntention.StopPlaying) },
            onSeek = { viewModel.action(RecordingsIntention.Seek(recording, it)) },
            // The item itself asks before it calls this.
            onDelete = { viewModel.action(RecordingsIntention.Delete(recording)) },
            onSummarize = { viewModel.action(RecordingsIntention.Summarize(recording)) },
            onTranscribe = { viewModel.action(RecordingsIntention.Transcribe(recording)) },
        )
    }
    // Playback stops when the app leaves the screen, and when the tab is swiped away.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) viewModel.action(RecordingsIntention.StopEverything)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.action(RecordingsIntention.StopEverything)
        }
    }

    val askForMicrophone = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            viewModel.action(RecordingsIntention.StartQuickRecording)
        } else {
            ToastHandler.toast(context, "Recording needs the microphone permission")
        }
    }

    LaunchedEffect(isRecordRequested) {
        if (!isRecordRequested) return@LaunchedEffect
        onRecordHandled()
        val isGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (isGranted) {
            viewModel.action(RecordingsIntention.StartQuickRecording)
        } else {
            askForMicrophone.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    if (state.isLoading) {
        CircularLoader()
    } else {
        AllRecordingsList(
            state = state,
            onOpenNote = { navigationViewModel.navigateTo(Navigation.ToModifyNote(it)) },
            actionsOf = actionsOf,
            onNewShown = { viewModel.action(RecordingsIntention.NewRecordingShown) },
        )
    }

    if (state.isQuickRecording) {
        RecordingDialog(
            elapsedMs = state.recordingElapsedMs,
            isPaused = state.isRecordingPaused,
            onTogglePause = { viewModel.action(RecordingsIntention.ToggleRecordingPause) },
            onStop = { viewModel.action(RecordingsIntention.StopRecording) },
            onCancel = { viewModel.action(RecordingsIntention.DiscardRecording) },
            notes = state.noteChoices,
            chosenNoteId = state.quickRecordingNoteId,
            onChooseNote = { viewModel.action(RecordingsIntention.ChooseQuickRecordingNote(it)) },
        )
    }
}

@Composable
private fun AllRecordingsList(
    state: RecordingsUiState,
    onOpenNote: (noteId: Int) -> Unit,
    actionsOf: (Recording) -> RecordingActions,
    onNewShown: () -> Unit = {},
) {
    if (state.notesWithRecordings.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                "No recordings yet. Tap the microphone here, or inside a note.",
                color = Nocturne.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 32.dp),
            )
        }
        return
    }
    // The list goes to the note of a recording that was just made, unless it is in view;
    // the recording itself then comes into view and lights up (RecordingRow).
    val listState = rememberLazyListState()
    val newNoteIndex = state.notesWithRecordings.indexOfFirst { note ->
        note.recordings.any { it.uuid == state.newRecordingUuid }
    }
    LaunchedEffect(state.newRecordingUuid, newNoteIndex) {
        if (state.newRecordingUuid == null || newNoteIndex < 0) return@LaunchedEffect
        if (listState.layoutInfo.visibleItemsInfo.none { it.index == newNoteIndex }) {
            listState.animateScrollToItem(newNoteIndex)
        }
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        // Room at the bottom, so the microphone button does not cover the last recording.
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(state.notesWithRecordings, key = { it.noteId }) { note ->
            NoteRecordingsCard(
                note = note,
                state = state,
                onOpenNote = { onOpenNote(note.noteId) },
                actionsOf = actionsOf,
                onNewShown = onNewShown,
            )
        }
    }
}

@Composable
private fun NoteRecordingsCard(
    note: NoteRecordings,
    state: RecordingsUiState,
    onOpenNote: () -> Unit,
    actionsOf: (Recording) -> RecordingActions,
    onNewShown: () -> Unit,
) {
    val hasNote = note.noteId != Recording.NO_NOTE
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Nocturne.surfaceContainerLow)
            // The frame opens the note; the recordings inside it keep their own taps.
            // Recordings that belong to no note have no note to open.
            .then(if (hasNote) Modifier.clickable(onClickLabel = "Open note", onClick = onOpenNote) else Modifier)
            .padding(12.dp),
    ) {
        Text(
            text = if (hasNote) note.noteTitle.ifBlank { "(untitled)" } else NO_NOTE_LABEL,
            color = Nocturne.onSurface,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, bottom = 8.dp),
        )
        note.recordings.forEachIndexed { index, recording ->
            if (index > 0) Spacer(Modifier.height(8.dp))
            RecordingRow(
                recording = recording,
                playback = state.playbackOf(recording),
                actions = actionsOf(recording),
                texts = state.texts[recording.id],
                aiTask = state.aiTasks[recording.id],
                background = Nocturne.surfaceContainerHigh,
                isNew = recording.uuid.isNotEmpty() && recording.uuid == state.newRecordingUuid,
                onNewShown = onNewShown,
                // A tap on a recording, outside its buttons, does nothing (it must not open the note).
                modifier = Modifier.pointerInput(Unit) { detectTapGestures { } },
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF111125)
@Composable
private fun AllRecordingsPreview() {
    AllRecordingsList(
        state = RecordingsUiState(
            isLoading = false,
            notesWithRecordings = listOf(
                NoteRecordings(
                    1, "Meeting with the architect",
                    listOf(
                        Recording(1, 1, File("a"), 42_000, 1_795_000_000_000L),
                        Recording(2, 1, File("b"), 125_000, 1_795_000_600_000L),
                    ),
                ),
                NoteRecordings(2, "", listOf(Recording(3, 2, File("c"), 9_000, 1_794_000_000_000L))),
            ),
            playingId = 2,
            playPositionMs = 30_000,
        ),
        onOpenNote = {}, actionsOf = { noRecordingActions },
    )
}
