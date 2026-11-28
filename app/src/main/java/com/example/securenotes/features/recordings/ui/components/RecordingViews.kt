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
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalTextStyle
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.securenotes.R
import com.example.securenotes.features.recordings.domain.Recording
import com.example.securenotes.features.transcript.domain.AiTaskKind
import com.example.securenotes.features.transcript.domain.RecordingTexts
import com.example.securenotes.shared.ui.components.AppDropdownMenu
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
)

/**
 * One recording, kept low: play or stop, when it was made and how long it is,
 * the AI menu (summary, transcribe), delete. A summary is one line under it.
 * Once the recording was transcribed, an arrow opens and closes the row; open,
 * it shows "Summary" and "Full Message" (the transcript) with a line between.
 * While the AI works on the recording, a spinner turns in place of the AI button.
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
                if (aiTask != null) {
                    // The AI is working on this recording: its button turns into a spinner.
                    Box(Modifier.size(width = 44.dp, height = ROW_HEIGHT), contentAlignment = Alignment.Center) {
                        WorkingSpinner(18.dp)
                    }
                } else {
                    RowButton(onClick = { isAiMenuOpen = true }) {
                        Icon(painterResource(R.drawable.ic_ai), contentDescription = "AI", tint = Nocturne.primary)
                    }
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
        val summary = texts?.summary
        val isOpen = transcript != null && isTranscriptOpen
        if (working != null) {
            Row(
                modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                WorkingSpinner(12.dp)
                Spacer(Modifier.width(8.dp))
                Text(working, color = Nocturne.outline, fontSize = 13.sp, maxLines = 1)
            }
        }
        if (isOpen) {
            // Open: "Summary" and its line, a divider, "Full Message" and the whole transcript.
            Column(modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp)) {
                if (summary != null) {
                    SectionTitle("Summary")
                    OneLineText(summary, Nocturne.onSurface, Modifier.padding(top = 2.dp))
                    Box(
                        Modifier
                            .padding(vertical = 10.dp)
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(Nocturne.outlineVariant),
                    )
                }
                SectionTitle("Full Message")
                SelectionContainer {
                    Text(
                        text = transcript.orEmpty(),
                        color = Nocturne.onSurface,
                        fontSize = 14.sp,
                        lineHeight = 21.sp,
                        // Hebrew text starts from the right, English from the left.
                        style = LocalTextStyle.current.copy(textDirection = TextDirection.Content),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                    )
                }
            }
        } else if (summary != null && working == null) {
            OneLineText(
                summary,
                Nocturne.onSurfaceVariant,
                Modifier.padding(start = 14.dp, end = 14.dp, bottom = 8.dp),
            )
        }
    }
}

@Composable
private fun WorkingSpinner(size: Dp) {
    CircularProgressIndicator(
        modifier = Modifier
            .size(size)
            .semantics { contentDescription = "Working" },
        color = Nocturne.tertiary,
        strokeWidth = 2.dp,
    )
}

@Composable
private fun SectionTitle(title: String) {
    Text(title, color = Nocturne.primary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp)
}

/**
 * Text that stays on one line and is never cut with "…": when it is too wide,
 * its letters get smaller until it fits (down to a size that can still be read).
 */
@Composable
private fun OneLineText(text: String, color: Color, modifier: Modifier = Modifier) {
    var fontSize by remember(text) { mutableStateOf(13.sp) }
    var isFitted by remember(text) { mutableStateOf(false) }
    Text(
        text = text,
        color = color,
        fontSize = fontSize,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        style = LocalTextStyle.current.copy(textDirection = TextDirection.Content),
        onTextLayout = { layout ->
            if (layout.hasVisualOverflow && fontSize.value > MIN_ONE_LINE_SP) {
                fontSize = (fontSize.value - 1f).sp
            } else {
                isFitted = true
            }
        },
        // Not drawn while it is still being fitted, so it does not flicker.
        modifier = modifier
            .fillMaxWidth()
            .drawWithContent { if (isFitted) drawContent() },
    )
}

private const val MIN_ONE_LINE_SP = 9f

/** For previews. */
val noRecordingActions = RecordingActions({}, {}, {}, {})

private val ROW_HEIGHT = 48.dp

/** A button of the row: the usual touch size sideways, but no taller than the row. */
@Composable
private fun RowButton(onClick: () -> Unit, icon: @Composable () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(width = 44.dp, height = ROW_HEIGHT)) { icon() }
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
