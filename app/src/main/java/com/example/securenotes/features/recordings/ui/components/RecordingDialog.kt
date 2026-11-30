package com.example.securenotes.features.recordings.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.securenotes.R
import com.example.securenotes.features.recordings.ui.NoteChoice
import com.example.securenotes.shared.ui.theme.Nocturne

private val recordingRed = Color(0xFFE5484D)

/**
 * The window of a running recording, wherever it was started. It is open
 * exactly while the recording runs: Pause holds it and Resume goes on in the
 * same recording, Stop saves it, the X in the corner (and Back) throws it away.
 *
 * A recording started inside a note belongs to that note: [fixedNoteTitle] is
 * its title, and it cannot be changed. A recording started from the Recordings
 * tab leaves [fixedNoteTitle] `null`: "Belongs to" then picks its note among
 * [notes]; left alone, it belongs to no note.
 */
@Composable
fun RecordingDialog(
    elapsedMs: Long,
    isPaused: Boolean,
    onTogglePause: () -> Unit,
    onStop: () -> Unit,
    onCancel: () -> Unit,
    fixedNoteTitle: String? = null,
    notes: List<NoteChoice> = emptyList(),
    /** `null` is no note. */
    chosenNoteId: Int? = null,
    onChooseNote: (Int?) -> Unit = {},
) {
    var isPickingNote by remember { mutableStateOf(false) }
    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(dismissOnClickOutside = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(Nocturne.surfaceContainerHigh)
                .padding(20.dp),
        ) {
            if (isPickingNote) {
                NotePicker(
                    notes = notes,
                    chosenNoteId = chosenNoteId,
                    onChoose = {
                        onChooseNote(it)
                        isPickingNote = false
                    },
                )
            } else {
                RecordingInProgress(
                    elapsedMs = elapsedMs,
                    isPaused = isPaused,
                    onTogglePause = onTogglePause,
                    noteTitle = (fixedNoteTitle ?: notes.firstOrNull { it.id == chosenNoteId }?.title)
                        ?.ifBlank { "(untitled)" }
                        ?: NO_NOTE_LABEL,
                    onPickNote = if (fixedNoteTitle == null) ({ isPickingNote = true }) else null,
                    onStop = onStop,
                    onCancel = onCancel,
                )
            }
        }
    }
}

@Composable
private fun ColumnScope.RecordingInProgress(
    elapsedMs: Long,
    isPaused: Boolean,
    onTogglePause: () -> Unit,
    noteTitle: String,
    /** `null`: the note cannot be changed. */
    onPickNote: (() -> Unit)?,
    onStop: () -> Unit,
    onCancel: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .background(if (isPaused) Nocturne.outline else recordingRed, CircleShape),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            if (isPaused) "Paused" else "Recording",
            color = Nocturne.onSurface,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.weight(1f))
        // In the corner, away from Pause and Stop: it throws the recording away.
        IconButton(
            onClick = onCancel,
            modifier = Modifier
                .offset(x = 10.dp, y = (-10).dp)
                .size(44.dp),
        ) {
            Icon(
                painterResource(R.drawable.ic_close_small),
                contentDescription = "Discard recording",
                tint = Nocturne.onSurfaceVariant,
                modifier = Modifier.size(24.dp),
            )
        }
    }
    Text(
        elapsedMs.asClock(),
        color = if (isPaused) Nocturne.onSurfaceVariant else recordingRed,
        fontSize = 44.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.align(Alignment.CenterHorizontally),
    )
    Spacer(Modifier.height(12.dp))
    Text("Belongs to", color = Nocturne.outline, fontSize = 12.sp)
    Spacer(Modifier.height(6.dp))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Nocturne.surfaceContainer)
            .then(
                if (onPickNote != null) Modifier.clickable(onClickLabel = "Choose the note", onClick = onPickNote)
                else Modifier,
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            noteTitle,
            color = Nocturne.onSurface,
            fontSize = 16.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (onPickNote != null) Text("Change", color = Nocturne.primary, fontSize = 13.sp)
    }
    Spacer(Modifier.height(20.dp))
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        WideButton(
            text = if (isPaused) "Resume" else "Pause",
            iconRes = if (isPaused) R.drawable.ic_mic else R.drawable.ic_pause,
            background = Nocturne.surfaceContainer,
            content = Nocturne.onSurface,
            onClick = onTogglePause,
            modifier = Modifier.weight(1f),
        )
        WideButton(
            text = "Stop",
            iconRes = R.drawable.ic_stop,
            background = recordingRed,
            content = Color.White,
            onClick = onStop,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun WideButton(
    text: String,
    iconRes: Int,
    background: Color,
    content: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(background)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(iconRes), contentDescription = null, tint = content, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, color = content, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

/** How "no note" is called where the user picks, and where such recordings are listed. */
const val NO_NOTE_LABEL = "Default (no note)"

@Composable
private fun NotePicker(notes: List<NoteChoice>, chosenNoteId: Int?, onChoose: (Int?) -> Unit) {
    Text("Belongs to", color = Nocturne.onSurface, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(12.dp))
    LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
        item {
            NoteLine(NO_NOTE_LABEL, isChosen = chosenNoteId == null, onClick = { onChoose(null) })
        }
        items(notes, key = { it.id }) { note ->
            NoteLine(
                title = note.title.ifBlank { "(untitled)" },
                isChosen = chosenNoteId == note.id,
                onClick = { onChoose(note.id) },
            )
        }
    }
}

@Composable
private fun NoteLine(title: String, isChosen: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            color = if (isChosen) Nocturne.primary else Nocturne.onSurface,
            fontSize = 16.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (isChosen) Icon(Icons.Default.Check, contentDescription = "Chosen", tint = Nocturne.primary)
    }
}

@Preview
@Composable
private fun RecordingDialogPreview() {
    RecordingDialog(
        elapsedMs = 42_000,
        isPaused = false, onTogglePause = {}, onStop = {}, onCancel = {},
        notes = listOf(NoteChoice(1, "Meeting with the architect"), NoteChoice(2, "Shopping")),
    )
}

@Preview
@Composable
private fun RecordingDialogInANotePreview() {
    RecordingDialog(
        elapsedMs = 42_000, isPaused = true, onTogglePause = {}, onStop = {}, onCancel = {},
        fixedNoteTitle = "Meeting with the architect",
    )
}
