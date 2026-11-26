package com.example.securenotes.features.recordings.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.securenotes.features.recordings.domain.NoteRecordings
import com.example.securenotes.features.recordings.domain.Recording
import com.example.securenotes.features.recordings.ui.components.DeleteRecordingDialog
import com.example.securenotes.features.recordings.ui.components.RecordingRow
import com.example.securenotes.navigation.Navigation
import com.example.securenotes.shared.ui.components.CircularLoader
import com.example.securenotes.shared.ui.locals.LocalNavigationViewModel
import com.example.securenotes.shared.ui.messagehandler.ToastHandler
import com.example.securenotes.shared.ui.theme.Nocturne
import java.io.File

/**
 * The Recordings tab: every note that has voice recordings, with them. A
 * recording can be played and deleted here; "Open note" goes to the full note.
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
    LaunchedEffect(Unit) {
        viewModel.event.collect { event ->
            if (event is RecordingsEvent.ShowMessage) ToastHandler.toast(context, event.message)
        }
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

    if (state.isLoading) {
        CircularLoader()
    } else {
        AllRecordingsList(
            state = state,
            onOpenNote = { navigationViewModel.navigateTo(Navigation.ToModifyNote(it)) },
            onTogglePlay = { viewModel.action(RecordingsIntention.TogglePlay(it)) },
            onDelete = { recordingToDelete = it },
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
    onTogglePlay: (Recording) -> Unit,
    onDelete: (Recording) -> Unit,
) {
    if (state.notesWithRecordings.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                "No recordings yet. Open a note and tap the microphone.",
                color = Nocturne.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 32.dp),
            )
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(state.notesWithRecordings, key = { it.noteId }) { note ->
            NoteRecordingsCard(
                note = note,
                playingId = state.playingId,
                playPositionMs = state.playPositionMs,
                onOpenNote = { onOpenNote(note.noteId) },
                onTogglePlay = onTogglePlay,
                onDelete = onDelete,
            )
        }
    }
}

@Composable
private fun NoteRecordingsCard(
    note: NoteRecordings,
    playingId: Int?,
    playPositionMs: Long,
    onOpenNote: () -> Unit,
    onTogglePlay: (Recording) -> Unit,
    onDelete: (Recording) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Nocturne.surfaceContainerLow)
            .padding(12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = note.noteTitle.ifBlank { "(untitled)" },
                color = Nocturne.onSurface,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Nocturne.primary.copy(alpha = 0.12f))
                    .clickable(onClick = onOpenNote)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Open note", color = Nocturne.primary, fontSize = 13.sp)
                Spacer(Modifier.width(4.dp))
                Icon(
                    Icons.Default.ArrowForward,
                    contentDescription = null,
                    tint = Nocturne.primary,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
        note.recordings.forEachIndexed { index, recording ->
            if (index > 0) Spacer(Modifier.height(8.dp))
            RecordingRow(
                recording = recording,
                isPlaying = playingId == recording.id,
                playPositionMs = playPositionMs,
                onTogglePlay = { onTogglePlay(recording) },
                onDelete = { onDelete(recording) },
                background = Nocturne.surfaceContainerHigh,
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
        onOpenNote = {}, onTogglePlay = {}, onDelete = {},
    )
}
