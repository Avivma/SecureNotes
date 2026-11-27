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
import com.example.securenotes.features.recordings.ui.components.AiKeyDialog
import com.example.securenotes.features.recordings.ui.components.DeleteRecordingDialog
import com.example.securenotes.features.recordings.ui.components.RecordingActions
import com.example.securenotes.features.recordings.ui.components.QuickRecordingDialog
import com.example.securenotes.features.recordings.ui.components.RecordButton
import com.example.securenotes.features.recordings.ui.components.RecordingRow
import com.example.securenotes.features.recordings.ui.components.noRecordingActions
import com.example.securenotes.navigation.Navigation
import com.example.securenotes.shared.ui.components.CircularLoader
import com.example.securenotes.shared.ui.locals.LocalNavigationViewModel
import com.example.securenotes.shared.ui.messagehandler.ToastHandler
import com.example.securenotes.shared.ui.theme.Nocturne
import java.io.File

/**
 * The Recordings tab: every note that has voice recordings, with them. A
 * recording can be played and deleted here; a tap on a note's frame opens the
 * note. "Record" at the bottom makes a recording and lets the user pick the
 * note it belongs to while it runs.
 * New recordings are made inside a note.
 */
@Composable
fun AllRecordingsScreen(
    viewModel: RecordingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val navigationViewModel = LocalNavigationViewModel.current
    var recordingToDelete by remember { mutableStateOf<Recording?>(null) }

    LaunchedEffect(Unit) {
        viewModel.action(RecordingsIntention.ShowAllNotes)
    }
    var isAiKeyDialogOpen by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        viewModel.event.collect { event ->
            when (event) {
                is RecordingsEvent.ShowMessage -> ToastHandler.toast(context, event.message)
                RecordingsEvent.AskForAiKey -> isAiKeyDialogOpen = true
            }
        }
    }
    val actionsOf: (Recording) -> RecordingActions = { recording ->
        RecordingActions(
            onTogglePlay = { viewModel.action(RecordingsIntention.TogglePlay(recording)) },
            onDelete = { recordingToDelete = recording },
            onSummarize = { viewModel.action(RecordingsIntention.Summarize(recording)) },
            onTranscribe = { viewModel.action(RecordingsIntention.Transcribe(recording)) },
            onAiKey = { isAiKeyDialogOpen = true },
        )
    }
    if (isAiKeyDialogOpen) {
        AiKeyDialog(
            onSave = {
                isAiKeyDialogOpen = false
                viewModel.action(RecordingsIntention.SaveAiKey(it))
            },
            onDismiss = { isAiKeyDialogOpen = false },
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

    if (state.isLoading) {
        CircularLoader()
    } else {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f)) {
                AllRecordingsList(
                    state = state,
                    onOpenNote = { navigationViewModel.navigateTo(Navigation.ToModifyNote(it)) },
                    actionsOf = actionsOf,
                )
            }
            RecordButton(
                isRecording = false,
                elapsedMs = 0L,
                onClick = {
                    val isGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                        PackageManager.PERMISSION_GRANTED
                    if (isGranted) {
                        viewModel.action(RecordingsIntention.StartQuickRecording)
                    } else {
                        askForMicrophone.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                onCancel = {},
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 16.dp),
            )
        }
    }

    if (state.isQuickRecording) {
        QuickRecordingDialog(
            elapsedMs = state.recordingElapsedMs,
            notes = state.noteChoices,
            chosenNoteId = state.quickRecordingNoteId,
            onChooseNote = { viewModel.action(RecordingsIntention.ChooseQuickRecordingNote(it)) },
            onStop = { viewModel.action(RecordingsIntention.StopRecording) },
            onCancel = { viewModel.action(RecordingsIntention.DiscardRecording) },
        )
    }

    recordingToDelete?.let { recording ->
        DeleteRecordingDialog(
            onConfirm = {
                recordingToDelete = null
                viewModel.action(RecordingsIntention.Delete(recording))
            },
            onDismiss = { recordingToDelete = null },
        )
    }
}

@Composable
private fun AllRecordingsList(
    state: RecordingsUiState,
    onOpenNote: (noteId: Int) -> Unit,
    actionsOf: (Recording) -> RecordingActions,
) {
    if (state.notesWithRecordings.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                "No recordings yet. Tap Record, or open a note and tap the microphone.",
                color = Nocturne.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 32.dp),
            )
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(state.notesWithRecordings, key = { it.noteId }) { note ->
            NoteRecordingsCard(
                note = note,
                state = state,
                onOpenNote = { onOpenNote(note.noteId) },
                actionsOf = actionsOf,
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
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Nocturne.surfaceContainerLow)
            // The frame opens the note; the recordings inside it keep their own taps.
            .clickable(onClickLabel = "Open note", onClick = onOpenNote)
            .padding(12.dp),
    ) {
        Text(
            text = note.noteTitle.ifBlank { "(untitled)" },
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
                isPlaying = state.playingId == recording.id,
                playPositionMs = state.playPositionMs,
                actions = actionsOf(recording),
                texts = state.texts[recording.id],
                aiTask = state.aiTasks[recording.id],
                background = Nocturne.surfaceContainerHigh,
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
