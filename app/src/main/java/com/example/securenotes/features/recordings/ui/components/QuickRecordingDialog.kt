package com.example.securenotes.features.recordings.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.securenotes.features.recordings.domain.DefaultRecordingsNoteUseCase
import com.example.securenotes.features.recordings.ui.NoteChoice
import com.example.securenotes.shared.ui.theme.Nocturne

private val recordingRed = Color(0xFFE5484D)

/**
 * The window of a recording made from the Recordings tab. It is open exactly
 * while the recording runs: Stop saves it, Cancel (and Back) throws it away,
 * and "Belongs to" picks its note, which is the "Default" note if left alone.
 */
@Composable
fun QuickRecordingDialog(
    elapsedMs: Long,
    notes: List<NoteChoice>,
    /** `null` is the "Default" note. */
    chosenNoteId: Int?,
    onChooseNote: (Int?) -> Unit,
    onStop: () -> Unit,
    onCancel: () -> Unit,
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
                    noteTitle = notes.firstOrNull { it.id == chosenNoteId }?.title?.ifBlank { "(untitled)" }
                        ?: DefaultRecordingsNoteUseCase.TITLE,
                    onPickNote = { isPickingNote = true },
                    onStop = onStop,
                    onCancel = onCancel,
                )
            }
        }
    }
}

@Composable
private fun RecordingInProgress(
    elapsedMs: Long,
    noteTitle: String,
    onPickNote: () -> Unit,
    onStop: () -> Unit,
    onCancel: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .background(recordingRed, CircleShape),
        )
        Spacer(Modifier.width(10.dp))
        Text("Recording", color = Nocturne.onSurface, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.weight(1f))
        Text(elapsedMs.asClock(), color = recordingRed, fontSize = 20.sp)
    }
    Spacer(Modifier.height(20.dp))
    Text("Belongs to", color = Nocturne.outline, fontSize = 12.sp)
    Spacer(Modifier.height(6.dp))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Nocturne.surfaceContainer)
            .clickable(onClickLabel = "Choose the note", onClick = onPickNote)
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
        Text("Change", color = Nocturne.primary, fontSize = 13.sp)
    }
    Spacer(Modifier.height(20.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = onCancel) { Text("Cancel", color = Nocturne.onSurfaceVariant) }
        Spacer(Modifier.width(8.dp))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(recordingRed)
                .clickable(onClick = onStop)
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(R.drawable.ic_stop), contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Stop", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun NotePicker(notes: List<NoteChoice>, chosenNoteId: Int?, onChoose: (Int?) -> Unit) {
    Text("Belongs to", color = Nocturne.onSurface, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(12.dp))
    // The note titled "Default" is the first line; it is not listed a second time.
    val others = notes.filter { it.title != DefaultRecordingsNoteUseCase.TITLE }
    LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
        item {
            NoteLine(DefaultRecordingsNoteUseCase.TITLE, isChosen = chosenNoteId == null, onClick = { onChoose(null) })
        }
        items(others, key = { it.id }) { note ->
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
private fun QuickRecordingDialogPreview() {
    QuickRecordingDialog(
        elapsedMs = 42_000,
        notes = listOf(NoteChoice(1, "Meeting with the architect"), NoteChoice(2, "Shopping")),
        chosenNoteId = null,
        onChooseNote = {}, onStop = {}, onCancel = {},
    )
}
