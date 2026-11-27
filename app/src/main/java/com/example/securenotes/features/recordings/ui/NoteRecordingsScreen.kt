package com.example.securenotes.features.recordings.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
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
import com.example.securenotes.features.recordings.domain.Recording
import com.example.securenotes.features.recordings.ui.components.AiKeyDialog
import com.example.securenotes.features.recordings.ui.components.DeleteRecordingDialog
import com.example.securenotes.features.recordings.ui.components.RecordingActions
import com.example.securenotes.features.recordings.ui.components.RecordButton
import com.example.securenotes.features.recordings.ui.components.RecordingRow
import com.example.securenotes.features.recordings.ui.components.noRecordingActions
import com.example.securenotes.navigation.Navigation
import com.example.securenotes.shared.ui.locals.LocalNavigationViewModel
import com.example.securenotes.shared.ui.messagehandler.ToastHandler
import com.example.securenotes.shared.ui.theme.Nocturne
import java.io.File

/**
 * All the voice recordings of one note: record a new one, play, delete.
 * Only the Stop button saves a running recording; going back throws it away.
 * (If the app itself is left or the phone is locked, the recording is kept.)
 *
 * @param startRecording start a new recording as soon as the screen opens.
 */
@Composable
fun NoteRecordingsScreen(
    noteId: Int,
    startRecording: Boolean = false,
    viewModel: RecordingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val navigationViewModel = LocalNavigationViewModel.current
    var recordingToDelete by remember { mutableStateOf<Recording?>(null) }

    LaunchedEffect(noteId) {
        viewModel.action(RecordingsIntention.ShowNote(noteId))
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
    // The app left the screen (or the phone was locked): the microphone and the speaker are let go.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) viewModel.action(RecordingsIntention.StopEverything)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    KeepScreenOn(enabled = state.isRecording)

    val askForMicrophone = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            viewModel.action(RecordingsIntention.StartRecording(noteId))
        } else {
            ToastHandler.toast(context, "Recording needs the microphone permission")
        }
    }

    val startOrAskForMicrophone = {
        val isGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (isGranted) {
            viewModel.action(RecordingsIntention.StartRecording(noteId))
        } else {
            askForMicrophone.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
    // Once only: not again after the screen is rebuilt (the phone was turned, the app came back).
    var startedOnOpen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (startRecording && !startedOnOpen) {
            startedOnOpen = true
            startOrAskForMicrophone()
        }
    }
    val goBack = {
        viewModel.action(RecordingsIntention.DiscardRecording)
        navigationViewModel.navigateTo(Navigation.Back)
    }
    BackHandler(enabled = state.isRecording, onBack = goBack)

    NoteRecordingsContent(
        state = state,
        onBack = goBack,
        onRecordClick = {
            if (state.isRecording) viewModel.action(RecordingsIntention.StopRecording) else startOrAskForMicrophone()
        },
        onCancelRecording = { viewModel.action(RecordingsIntention.DiscardRecording) },
        actionsOf = actionsOf,
    )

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
private fun NoteRecordingsContent(
    state: RecordingsUiState,
    onBack: () -> Unit,
    onRecordClick: () -> Unit,
    onCancelRecording: () -> Unit,
    actionsOf: (Recording) -> RecordingActions,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Nocturne.surface)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Nocturne.primary)
            }
            Column(modifier = Modifier.padding(start = 4.dp)) {
                Text("Voice recordings", color = Nocturne.onSurface, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = state.noteTitle.ifBlank { "(untitled)" },
                    color = Nocturne.outline,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Box(modifier = Modifier.weight(1f)) {
            if (state.recordings.isEmpty() && !state.isLoading) {
                Text(
                    "No recordings on this note yet.",
                    color = Nocturne.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.recordings, key = { it.id }) { recording ->
                    RecordingRow(
                        recording = recording,
                        isPlaying = state.playingId == recording.id,
                        playPositionMs = state.playPositionMs,
                        actions = actionsOf(recording),
                        texts = state.texts[recording.id],
                        aiTask = state.aiTasks[recording.id],
                    )
                }
            }
        }

        Column(modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 16.dp)) {
            RecordButton(
                isRecording = state.isRecording,
                elapsedMs = state.recordingElapsedMs,
                onClick = onRecordClick,
                onCancel = onCancelRecording,
            )
        }
    }
}

/** While recording, the screen stays on: a screen that turns off would end the recording. */
@Composable
private fun KeepScreenOn(enabled: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, enabled) {
        view.keepScreenOn = enabled
        onDispose { view.keepScreenOn = false }
    }
}

@Preview(showBackground = true)
@Composable
private fun NoteRecordingsPreview() {
    NoteRecordingsContent(
        state = RecordingsUiState(
            isLoading = false,
            noteTitle = "Meeting with the architect",
            recordings = listOf(
                Recording(1, 1, File("a"), 42_000, 1_795_000_000_000L),
                Recording(2, 1, File("b"), 125_000, 1_795_000_600_000L),
            ),
            playingId = 2,
            playPositionMs = 30_000,
        ),
        onBack = {}, onRecordClick = {}, onCancelRecording = {}, actionsOf = { noRecordingActions },
    )
}
