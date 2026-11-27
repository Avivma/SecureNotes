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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.securenotes.R
import com.example.securenotes.features.recordings.domain.Recording
import com.example.securenotes.shared.ui.theme.Nocturne
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** One recording: play or stop, when it was made, how long it is, delete. */
@Composable
fun RecordingRow(
    recording: Recording,
    isPlaying: Boolean,
    playPositionMs: Long,
    onTogglePlay: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    background: Color = Nocturne.surfaceContainer,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(background)
            .padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onTogglePlay) {
            if (isPlaying) {
                Icon(painterResource(R.drawable.ic_stop), contentDescription = "Stop", tint = Nocturne.tertiary)
            } else {
                Icon(Icons.Default.PlayArrow, contentDescription = "Play", tint = Nocturne.primary)
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(recording.createdAt.asRecordingDate(), color = Nocturne.onSurface, fontSize = 14.sp)
            Spacer(Modifier.height(2.dp))
            if (isPlaying) {
                LinearProgressIndicator(
                    progress = progressOf(playPositionMs, recording.durationMs),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 3.dp, bottom = 4.dp),
                    color = Nocturne.tertiary,
                    trackColor = Nocturne.outlineVariant,
                )
            }
            Text(
                text = if (isPlaying) {
                    playPositionMs.asClock() + " / " + recording.durationMs.asClock()
                } else {
                    recording.durationMs.asClock()
                },
                color = Nocturne.outline,
                fontSize = 12.sp,
            )
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Default.Delete, contentDescription = "Delete recording", tint = Nocturne.outline)
        }
    }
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
