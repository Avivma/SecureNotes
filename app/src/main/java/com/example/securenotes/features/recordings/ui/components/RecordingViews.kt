package com.example.securenotes.features.recordings.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.securenotes.R
import com.example.securenotes.features.recordings.domain.Recording
import com.example.securenotes.features.transcript.domain.AiTaskKind
import com.example.securenotes.features.transcript.domain.RecordingTexts
import com.example.securenotes.shared.ui.components.AppDropdownMenu
import com.example.securenotes.shared.ui.components.AppMenuDivider
import com.example.securenotes.shared.ui.components.AppMenuItem
import com.example.securenotes.shared.ui.theme.Nocturne
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** What the user can ask of one recording. */
class RecordingActions(
    val onTogglePlay: () -> Unit,
    val onDelete: () -> Unit,
    val onSummarize: () -> Unit,
    val onTranscribe: () -> Unit,
    val onAiKey: () -> Unit,
)

/**
 * One recording, kept low: play or stop, when it was made and how long it is,
 * the AI menu (summary, transcribe), delete. A summary is shown under it. Once
 * the recording was transcribed, an arrow opens and closes the transcript.
 */
@Composable
fun RecordingRow(
    recording: Recording,
    isPlaying: Boolean,
    playPositionMs: Long,
    actions: RecordingActions,
    modifier: Modifier = Modifier,
    background: Color = Nocturne.surfaceContainer,
    texts: RecordingTexts? = null,
    /** The AI work running on this recording, or `null`. */
    aiTask: AiTaskKind? = null,
) {
    var isTranscriptOpen by rememberSaveable(recording.id) { mutableStateOf(false) }
    var isAiMenuOpen by remember { mutableStateOf(false) }
    val transcript = texts?.transcript
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(background),
    ) {
        Row(
            modifier = Modifier.height(ROW_HEIGHT),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RowButton(onClick = actions.onTogglePlay) {
                if (isPlaying) {
                    Icon(painterResource(R.drawable.ic_stop), contentDescription = "Stop", tint = Nocturne.tertiary)
                } else {
                    Icon(Icons.Default.PlayArrow, contentDescription = "Play", tint = Nocturne.primary)
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        recording.createdAt.asRecordingDate(),
                        color = Nocturne.onSurface,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isPlaying) {
                            playPositionMs.asClock() + " / " + recording.durationMs.asClock()
                        } else {
                            recording.durationMs.asClock()
                        },
                        color = Nocturne.outline,
                        fontSize = 12.sp,
                        maxLines = 1,
                    )
                }
                if (isPlaying) {
                    LinearProgressIndicator(
                        progress = progressOf(playPositionMs, recording.durationMs),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 3.dp),
                        color = Nocturne.tertiary,
                        trackColor = Nocturne.outlineVariant,
                    )
                }
            }
            if (transcript != null) {
                RowButton(onClick = { isTranscriptOpen = !isTranscriptOpen }) {
                    Icon(
                        if (isTranscriptOpen) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = if (isTranscriptOpen) "Hide the transcript" else "Show the transcript",
                        tint = Nocturne.primary,
                    )
                }
            }
            Box {
                RowButton(onClick = { isAiMenuOpen = true }) {
                    Icon(
                        painterResource(R.drawable.ic_ai),
                        contentDescription = "AI",
                        tint = if (aiTask != null) Nocturne.tertiary else Nocturne.primary,
                    )
                }
                AppDropdownMenu(isOpen = isAiMenuOpen, onDismiss = { isAiMenuOpen = false }) {
                    val close = { isAiMenuOpen = false }
                    AppMenuItem("Summary", painterResource(R.drawable.ic_ai), close, onClick = actions.onSummarize)
                    AppMenuItem(
                        "Transcribe",
                        painterResource(R.drawable.ic_transcript),
                        close,
                        onClick = {
                            // The transcript that was asked for is shown as soon as it arrives.
                            isTranscriptOpen = true
                            actions.onTranscribe()
                        },
                    )
                    AppMenuDivider()
                    AppMenuItem("API key", rememberVectorPainter(Icons.Default.Lock), close, onClick = actions.onAiKey)
                }
            }
            RowButton(onClick = actions.onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete recording", tint = Nocturne.outline)
            }
        }
        val working = when (aiTask) {
            AiTaskKind.TRANSCRIBE -> "Transcribing…"
            AiTaskKind.SUMMARIZE -> "Summarizing…"
            null -> null
        }
        (working ?: texts?.summary)?.let { line ->
            Text(
                text = line,
                color = if (working != null) Nocturne.outline else Nocturne.onSurfaceVariant,
                fontSize = 13.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                // Hebrew text starts from the right, English from the left.
                style = LocalTextStyle.current.copy(textDirection = TextDirection.Content),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, bottom = 8.dp),
            )
        }
        if (transcript != null && isTranscriptOpen) {
            SelectionContainer {
                Text(
                    text = transcript,
                    color = Nocturne.onSurface,
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                    style = LocalTextStyle.current.copy(textDirection = TextDirection.Content),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 10.dp),
                )
            }
        }
    }
}

/** For previews. */
val noRecordingActions = RecordingActions({}, {}, {}, {}, {})

private val ROW_HEIGHT = 48.dp

/** A button of the row: the usual touch size sideways, but no taller than the row. */
@Composable
private fun RowButton(onClick: () -> Unit, icon: @Composable () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(width = 44.dp, height = ROW_HEIGHT)) { icon() }
}

/** Asks for the user's own Gemini API key; an empty field removes the saved one. */
@Composable
fun AiKeyDialog(onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var key by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Nocturne.surfaceContainerHigh,
        title = { Text("Gemini API key", color = Nocturne.onSurface) },
        text = {
            Column {
                Text(
                    "Summaries and transcripts are made by Google's Gemini. A recording you ask about is sent " +
                        "to Google. Create a free key at aistudio.google.com and paste it here; it stays on " +
                        "this phone. Saving an empty field removes the key.",
                    color = Nocturne.onSurfaceVariant,
                    fontSize = 14.sp,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = key,
                    onValueChange = { key = it },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    placeholder = { Text("Paste the key", color = Nocturne.outline) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(key.trim()) }) { Text("Save", color = Nocturne.primary) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = Nocturne.onSurfaceVariant) }
        },
    )
}

/** The wide button that starts a recording, and stops it while it runs (showing its length so far). */
@Composable
fun RecordButton(
    isRecording: Boolean,
    elapsedMs: Long,
    onClick: () -> Unit,
    /** The X shown while recording: stop and throw the recording away. */
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val recordingRed = Color(0xFFE5484D)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (isRecording) recordingRed.copy(alpha = 0.16f) else Nocturne.primary.copy(alpha = 0.12f))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(if (isRecording) recordingRed else Nocturne.primary, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(if (isRecording) R.drawable.ic_stop else R.drawable.ic_mic),
                contentDescription = null,
                tint = if (isRecording) Color.White else Nocturne.onPrimaryFixed,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (isRecording) "Stop recording" else "Record",
                color = Nocturne.onSurface,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
            )
            if (isRecording) {
                Text(elapsedMs.asClock(), color = recordingRed, fontSize = 14.sp)
            }
        }
        if (isRecording) {
            IconButton(onClick = onCancel) {
                Icon(Icons.Default.Close, contentDescription = "Cancel recording", tint = Nocturne.onSurfaceVariant)
            }
        }
    }
}

/** Asks before a recording is deleted; it cannot be undone. */
@Composable
fun DeleteRecordingDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Nocturne.surfaceContainerHigh,
        title = { Text("Delete recording?", color = Nocturne.onSurface) },
        text = { Text("It cannot be brought back.", color = Nocturne.onSurfaceVariant) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text("Delete", color = Nocturne.error) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = Nocturne.primary) }
        },
    )
}

private fun progressOf(positionMs: Long, durationMs: Long): Float =
    if (durationMs <= 0L) 0f else (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)

/** Minutes and seconds, for example "1:05". */
fun Long.asClock(): String {
    val totalSeconds = this / 1000
    return "%d:%02d".format(Locale.ENGLISH, totalSeconds / 60, totalSeconds % 60)
}

private fun Long.asRecordingDate(): String =
    RECORDING_DATE_FORMAT.format(Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()))

private val RECORDING_DATE_FORMAT = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH)
