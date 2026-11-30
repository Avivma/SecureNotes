package com.example.securenotes.features.recordings.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.securenotes.R
import com.example.securenotes.features.recordings.domain.Recording
import com.example.securenotes.features.recordings.ui.RecordingPlayback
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
    /** Play; pause while it plays; go on while it is paused. */
    val onTogglePlay: () -> Unit,
    /** Stop and go back to the start. */
    val onStop: () -> Unit,
    /** Jump to this place, in milliseconds. */
    val onSeek: (Long) -> Unit,
    /** Called once the user said yes to the question the item asks. */
    val onDelete: () -> Unit,
    val onSummarize: () -> Unit,
    val onTranscribe: () -> Unit,
)

/**
 * One recording, the same wherever it is shown (the Recordings tab, a note's
 * recordings, inside a note's text):
 *
 * - play, which is pause while it plays, and next to it stop once it was started;
 * - the date and the time it was made;
 * - the AI menu (summary, transcribe), a spinner while the AI works;
 * - delete, which asks inside the item before it deletes;
 * - a bar that shows the place in the recording and can be dragged;
 * - the summary, on one line, once the user asked for one;
 * - once the recording was transcribed, a wide button that opens and closes
 *   "Summary" and "Full Message".
 *
 * @param playback how this recording stands in the player; `null` when it is not loaded there.
 */
@Composable
fun RecordingRow(
    recording: Recording,
    playback: RecordingPlayback?,
    actions: RecordingActions,
    modifier: Modifier = Modifier,
    background: Color = Nocturne.surfaceContainer,
    texts: RecordingTexts? = null,
    /** The AI work running on this recording, or `null`. */
    aiTask: AiTaskKind? = null,
) {
    var isOpen by rememberSaveable(recording.id) { mutableStateOf(false) }
    var isAiMenuOpen by remember { mutableStateOf(false) }
    var isAskingToDelete by remember(recording.id) { mutableStateOf(false) }
    val transcript = texts?.transcript
    val summary = texts?.summary
    val isShownOpen = transcript != null && isOpen
    val isPlaying = playback != null && !playback.isPaused

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(background)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = actions.onTogglePlay,
                modifier = Modifier.size(44.dp),
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = Nocturne.primary,
                    contentColor = Nocturne.onPrimaryFixed,
                ),
            ) {
                if (isPlaying) {
                    Icon(painterResource(R.drawable.ic_pause), contentDescription = "Pause")
                } else {
                    Icon(Icons.Default.PlayArrow, contentDescription = "Play")
                }
            }
            if (playback != null) {
                Spacer(Modifier.width(6.dp))
                IconButton(
                    onClick = actions.onStop,
                    modifier = Modifier.size(40.dp),
                    colors = IconButtonDefaults.iconButtonColors(containerColor = Nocturne.surfaceContainerHighest),
                ) {
                    Icon(
                        painterResource(R.drawable.ic_stop),
                        contentDescription = "Stop",
                        tint = Nocturne.tertiary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 10.dp),
            ) {
                Text(
                    recording.createdAt.formatted(RECORDING_DATE),
                    color = Nocturne.onSurface,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    recording.createdAt.formatted(RECORDING_TIME),
                    color = Nocturne.onSurfaceVariant,
                    fontSize = 13.sp,
                    maxLines = 1,
                )
            }
            Box {
                if (aiTask != null) {
                    // The AI is working on this recording: its button turns into a spinner.
                    Box(Modifier.size(BUTTON), contentAlignment = Alignment.Center) { WorkingSpinner(20.dp) }
                } else {
                    IconButton(onClick = { isAiMenuOpen = true }, modifier = Modifier.size(BUTTON)) {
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
                            isOpen = true
                            actions.onTranscribe()
                        },
                    )
                }
            }
            IconButton(onClick = { isAskingToDelete = true }, modifier = Modifier.size(BUTTON)) {
                Icon(Icons.Default.Delete, contentDescription = "Delete recording", tint = Nocturne.outline)
            }
        }

        PlaceBar(recording.durationMs, playback?.positionMs ?: 0L, actions.onSeek)

        when (aiTask) {
            AiTaskKind.TRANSCRIBE -> "Transcribing…"
            AiTaskKind.SUMMARIZE -> "Summarizing…"
            null -> null
        }?.let { working ->
            Text(working, color = Nocturne.onSurfaceVariant, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 4.dp))
        }

        if (isAskingToDelete) {
            DeleteQuestion(
                onCancel = { isAskingToDelete = false },
                onDelete = {
                    isAskingToDelete = false
                    actions.onDelete()
                },
            )
        }

        if (transcript != null) {
            // One line that opens and closes the item: the summary (or how the message begins) and an arrow.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(
                        role = Role.Button,
                        onClickLabel = if (isOpen) "Hide full message" else "Show full message",
                    ) { isOpen = !isOpen }
                    .padding(start = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (summary != null) {
                    OneLineText(summary, Nocturne.onSurfaceVariant, Modifier.weight(1f))
                } else {
                    Text(
                        text = transcript,
                        color = Nocturne.onSurfaceVariant,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = LocalTextStyle.current.copy(textDirection = TextDirection.Content),
                        modifier = Modifier.weight(1f),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(Nocturne.surfaceContainerHighest, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (isOpen) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        tint = Nocturne.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        } else if (summary != null) {
            OneLineText(summary, Nocturne.onSurfaceVariant, Modifier.padding(horizontal = 4.dp))
        }

        if (isShownOpen) {
            // Open: "Summary" and its line, a divider, "Full Message" and the whole transcript.
            Column(
                modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (summary != null) {
                    Column {
                        SectionTitle("Summary")
                        OneLineText(summary, Nocturne.onSurface, Modifier.padding(top = 4.dp))
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(Nocturne.outlineVariant),
                    )
                }
                Column {
                    SectionTitle("Full Message")
                    SelectionContainer {
                        Text(
                            text = transcript.orEmpty(),
                            color = Nocturne.onSurface,
                            fontSize = 15.sp,
                            lineHeight = 22.sp,
                            // Hebrew text starts from the right, English from the left.
                            style = LocalTextStyle.current.copy(textDirection = TextDirection.Content),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * The place in the recording: the time so far, a bar that can be dragged, the
 * whole length. While it is dragged the bar follows the finger; the jump is
 * made when the finger lets go.
 */
@Composable
private fun PlaceBar(durationMs: Long, positionMs: Long, onSeek: (Long) -> Unit) {
    var dragged by remember { mutableStateOf<Float?>(null) }
    val length = durationMs.coerceAtLeast(1L).toFloat()
    val shown = dragged ?: positionMs.toFloat().coerceIn(0f, length)
    Row(
        modifier = Modifier.padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(shown.toLong().asClock(), color = Nocturne.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.width(34.dp))
        Slider(
            value = shown,
            onValueChange = { dragged = it },
            onValueChangeFinished = {
                dragged?.let { onSeek(it.toLong()) }
                dragged = null
            },
            valueRange = 0f..length,
            colors = SliderDefaults.colors(
                thumbColor = Nocturne.onSurface,
                activeTrackColor = Nocturne.tertiary,
                inactiveTrackColor = Nocturne.outlineVariant,
            ),
            modifier = Modifier
                .weight(1f)
                .height(32.dp)
                .semantics { contentDescription = "Place in the recording" },
        )
        Text(
            durationMs.asClock(),
            color = Nocturne.onSurfaceVariant,
            fontSize = 12.sp,
            textAlign = TextAlign.End,
            modifier = Modifier.width(34.dp),
        )
    }
}

/** Asked inside the item, in place of a window over the screen. A deleted recording cannot be brought back. */
@Composable
private fun DeleteQuestion(onCancel: () -> Unit, onDelete: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Nocturne.surfaceContainerHighest)
            .padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Delete this recording?", color = Nocturne.onSurface, fontSize = 14.sp, modifier = Modifier.weight(1f))
        TextButton(onClick = onCancel) { Text("Cancel", color = Nocturne.primary) }
        TextButton(onClick = onDelete) { Text("Delete", color = Nocturne.error) }
    }
}

@Composable
private fun WorkingSpinner(size: Dp) {
    CircularProgressIndicator(
        modifier = Modifier
            .size(size)
            .semantics { contentDescription = "Working" },
        color = Nocturne.tertiary,
        strokeWidth = 2.5.dp,
    )
}

@Composable
private fun SectionTitle(title: String) {
    Text(title, color = Nocturne.primary, fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.5.sp)
}

/**
 * Text that stays on one line and is never cut with "…": when it is too wide,
 * its letters get smaller until it fits (down to a size that can still be read).
 */
@Composable
private fun OneLineText(text: String, color: Color, modifier: Modifier = Modifier) {
    var fontSize by remember(text) { mutableStateOf(14.sp) }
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

/** The size of the item's plain buttons (AI, delete). */
private val BUTTON = 40.dp

/** For previews. */
val noRecordingActions = RecordingActions({}, {}, {}, {}, {}, {})

/** The wide button that starts a recording. While it runs, [RecordingDialog] is shown. */
@Composable
fun RecordButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Nocturne.primary.copy(alpha = 0.12f))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(Nocturne.primary, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_mic),
                contentDescription = null,
                tint = Nocturne.onPrimaryFixed,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Text("Record", color = Nocturne.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Medium)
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

/** Minutes and seconds, for example "1:05". */
fun Long.asClock(): String {
    val totalSeconds = this / 1000
    return "%d:%02d".format(Locale.ENGLISH, totalSeconds / 60, totalSeconds % 60)
}

private fun Long.formatted(format: DateTimeFormatter): String =
    format.format(Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()))

private val RECORDING_DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
private val RECORDING_TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)
