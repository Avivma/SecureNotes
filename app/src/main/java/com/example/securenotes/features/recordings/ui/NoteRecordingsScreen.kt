package com.example.securenotes.features.recordings.ui

import com.example.securenotes.R
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.FloatingActionButton
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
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
import com.example.securenotes.features.recordings.ui.components.RecordingActions
import com.example.securenotes.features.recordings.ui.components.RecordingDialog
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
 * @param highlightUuid a recording that was just made in the note: it is scrolled to and lit up, once.
 */
@Composable
fun NoteRecordingsScreen(
    noteId: Int,
    startRecording: Boolean = false,
    highlightUuid: String = "",
    viewModel: RecordingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val navigationViewModel = LocalNavigationViewModel.current

    LaunchedEffect(noteId) {
        viewModel.action(RecordingsIntention.ShowNote(noteId))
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
    var highlightedOnOpen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (highlightUuid.isNotEmpty() && !highlightedOnOpen) {
            highlightedOnOpen = true
            viewModel.action(RecordingsIntention.ShowAsNew(highlightUuid))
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
        onRecordClick = { startOrAskForMicrophone() },
        actionsOf = actionsOf,
        onNewShown = { viewModel.action(RecordingsIntention.NewRecordingShown) },
    )

    if (state.isRecording) {
        RecordingDialog(
            elapsedMs = state.recordingElapsedMs,
            isPaused = state.isRecordingPaused,
            onTogglePause = { viewModel.action(RecordingsIntention.ToggleRecordingPause) },
            onStop = { viewModel.action(RecordingsIntention.StopRecording) },
            onCancel = { viewModel.action(RecordingsIntention.DiscardRecording) },
        )
    }
}

@Composable
private fun NoteRecordingsContent(
    state: RecordingsUiState,
    onBack: () -> Unit,
    onRecordClick: () -> Unit,
    actionsOf: (Recording) -> RecordingActions,
    onNewShown: () -> Unit = {},
) {
    // The list goes to a recording that was just made, unless it is in view; it then lights up (RecordingRow).
    val listState = rememberLazyListState()
    val newIndex = state.recordings.indexOfFirst { it.uuid.isNotEmpty() && it.uuid == state.newRecordingUuid }
    LaunchedEffect(state.newRecordingUuid, newIndex) {
        if (newIndex < 0) return@LaunchedEffect
        if (listState.layoutInfo.visibleItemsInfo.none { it.index == newIndex }) {
            listState.animateScrollToItem(newIndex)
        }
    }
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
                state = listState,
                modifier = Modifier.fillMaxSize(),
                // Room at the bottom, so the microphone button does not cover the last recording.
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.recordings, key = { it.id }) { recording ->
                    RecordingRow(
                        recording = recording,
                        playback = state.playbackOf(recording),
                        actions = actionsOf(recording),
                        texts = state.texts[recording.id],
                        aiTask = state.aiTasks[recording.id],
                        isNew = recording.uuid.isNotEmpty() && recording.uuid == state.newRecordingUuid,
                        onNewShown = onNewShown,
                    )
                }
            }
            // The same round button as "+" on the home screen.
            FloatingActionButton(
                onClick = onRecordClick,
                shape = CircleShape,
                containerColor = Nocturne.inversePrimary,
                contentColor = Nocturne.onSurface,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .size(56.dp),
            ) {
                Icon(painterResource(R.drawable.ic_mic), contentDescription = "Record")
            }
        }
    }
}

/** While recording, the screen stays on: a screen that turns off would end the recording. */
@Composable
internal fun KeepScreenOn(enabled: Boolean) {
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
        onBack = {}, onRecordClick = {}, actionsOf = { noRecordingActions },
    )
}
