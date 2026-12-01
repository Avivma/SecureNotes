package com.example.securenotes.features.recordings.ui.components

import kotlinx.coroutines.delay
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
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
import com.example.securenotes.features.recordings.domain.InlineState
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
 * - delete, which asks in a small window before it deletes;
 * - a bar that shows the place in the recording and can be dragged;
 * - the summary, on one line, once the user asked for one;
 * - once the recording was transcribed, a wide button that opens and closes
 *   "Summary" and "Full Message".
 *
 * Inside a note's text ([inline]) it has two sizes. Small is one line: play,
 * the bar, the length, delete, and the summary beneath. Normal is the whole
 * item. A button with two slanted arrows, at the end of the top row, goes from
 * one to the other; the arrow on the summary line still opens the message.
 *
 * @param playback how this recording stands in the player; `null` when it is not loaded there.
 */
@OptIn(ExperimentalFoundationApi::class)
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
    /** It was just made: it is brought into view and lit up for a moment, then [onNewShown] is called. */
    isNew: Boolean = false,
    onNewShown: () -> Unit = {},
    /** Inside a note's text: its size and whether its message is open, which are remembered. */
    inline: InlineControls? = null,
) {
    val shape = RoundedCornerShape(16.dp)
    val glow = remember { Animatable(0f) }
    val bringIntoView = remember { BringIntoViewRequester() }
    val currentOnNewShown by rememberUpdatedState(onNewShown)
    LaunchedEffect(isNew) {
        if (!isNew) return@LaunchedEffect
        // After the list placed it; nothing moves if it is already in view.
        delay(150)
        bringIntoView.bringIntoView()
        glow.animateTo(1f, tween(350))
        delay(700)
        glow.animateTo(0f, tween(900))
        currentOnNewShown()
    }
    // In a list the item only remembers it while the screen lives; inside a note it is kept with the recording.
    var isOpenHere by rememberSaveable(recording.id) { mutableStateOf(false) }
    val isOpen = inline?.state?.isMessageOpen ?: isOpenHere
    val setOpen: (Boolean) -> Unit = { open ->
        if (inline != null) inline.onChange(inline.state.copy(isMessageOpen = open)) else isOpenHere = open
    }
    var isAiMenuOpen by remember { mutableStateOf(false) }
    var isAskingToDelete by remember(recording.id) { mutableStateOf(false) }
    val transcript = texts?.transcript
    val summary = texts?.summary
    val isShownOpen = transcript != null && isOpen
    val isPlaying = playback != null && !playback.isPaused

    if (isAskingToDelete) {
        DeleteRecordingDialog(
            onConfirm = {
                isAskingToDelete = false
                actions.onDelete()
            },
            onDismiss = { isAskingToDelete = false },
        )
    }

    if (inline != null && inline.state.isSmall) {
        SmallRecording(
            recording = recording,
            playback = playback,
            actions = actions,
            summary = summary,
            background = background,
            onAskToDelete = { isAskingToDelete = true },
            onMakeNormal = { inline.onChange(inline.state.copy(isSmall = false)) },
            modifier = modifier,
        )
        return
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .bringIntoViewRequester(bringIntoView)
            .clip(shape)
            .background(background)
            .background(Nocturne.primary.copy(alpha = 0.14f * glow.value))
            .border(2.dp, Nocturne.primary.copy(alpha = glow.value), shape)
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
                            setOpen(true)
                            actions.onTranscribe()
                        },
                    )
                }
            }
            IconButton(onClick = { isAskingToDelete = true }, modifier = Modifier.size(BUTTON)) {
                Icon(Icons.Default.Delete, contentDescription = "Delete recording", tint = Nocturne.outline)
            }
            if (inline != null) {
                IconButton(
                    onClick = { inline.onChange(inline.state.copy(isSmall = true)) },
                    modifier = Modifier.size(BUTTON),
                ) {
                    Icon(
                        painterResource(R.drawable.ic_size_smaller),
                        contentDescription = "Make the recording small",
                        tint = Nocturne.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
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
                    ) { setOpen(!isOpen) }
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

/** The size of a recording inside a note's text and whether its message is open, and how to change them. */
class InlineControls(val state: InlineState, val onChange: (InlineState) -> Unit)

/**
 * The small form of a recording inside a note's text: one line with play
 * (pause while it plays), the bar, the length, delete, and the button that
 * makes it normal; the summary beneath, if there is one.
 */
@Composable
private fun SmallRecording(
    recording: Recording,
    playback: RecordingPlayback?,
    actions: RecordingActions,
    summary: String?,
    background: Color,
    onAskToDelete: () -> Unit,
    onMakeNormal: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isPlaying = playback != null && !playback.isPaused
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(background)
            .padding(start = 6.dp, end = 4.dp, top = 6.dp, bottom = if (summary != null) 10.dp else 6.dp),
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
            PlaceSlider(
                durationMs = recording.durationMs,
                positionMs = playback?.positionMs ?: 0L,
                onSeek = actions.onSeek,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp),
            )
            Text(recording.durationMs.asClock(), color = Nocturne.onSurfaceVariant, fontSize = 12.sp)
            IconButton(onClick = onAskToDelete, modifier = Modifier.size(BUTTON)) {
                Icon(Icons.Default.Delete, contentDescription = "Delete recording", tint = Nocturne.outline)
            }
            IconButton(onClick = onMakeNormal, modifier = Modifier.size(BUTTON)) {
                Icon(
                    painterResource(R.drawable.ic_size_larger),
                    contentDescription = "Make the recording larger",
                    tint = Nocturne.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        if (summary != null) {
            OneLineText(summary, Nocturne.onSurfaceVariant, Modifier.padding(horizontal = 10.dp))
        }
    }
}

/** The bar alone: it follows the finger while dragged; the jump is made when the finger lets go. */
@Composable
private fun PlaceSlider(
    durationMs: Long,
    positionMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var dragged by remember { mutableStateOf<Float?>(null) }
    val length = durationMs.coerceAtLeast(1L).toFloat()
    val shown = dragged ?: positionMs.toFloat().coerceIn(0f, length)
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
        modifier = modifier
            .height(32.dp)
            .semantics { contentDescription = "Place in the recording" },
    )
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

/** Asks before a recording is deleted; it cannot be undone. */
@Composable
fun DeleteRecordingDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Nocturne.surfaceContainerHigh,
        title = { Text("Delete this recording?", color = Nocturne.onSurface) },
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
