package com.example.securenotes.features.modifynote.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.securenotes.R
import com.example.securenotes.shared.ui.theme.Nocturne
import kotlinx.coroutines.delay

/**
 * A chip above the note's text saying how many voice recordings the note has.
 * Tapping it opens the screen with them. Nothing is shown for a note without recordings.
 * It lights up for a moment when a recording was just made from the note ([newRecordingUuid]).
 */
@Composable
fun NoteExtrasBar(
    recordingsCount: Int,
    onRecordingsClick: () -> Unit,
    newRecordingUuid: String? = null,
) {
    val glow = remember { Animatable(0f) }
    LaunchedEffect(newRecordingUuid) {
        if (newRecordingUuid == null) return@LaunchedEffect
        // Two slow pulses, so it is noticed after the recording window closes.
        repeat(2) {
            glow.animateTo(1f, tween(350))
            delay(450)
            glow.animateTo(0f, tween(700))
        }
    }
    if (recordingsCount == 0) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .graphicsLayer {
                    scaleX = 1f + 0.06f * glow.value
                    scaleY = 1f + 0.06f * glow.value
                }
                .clip(RoundedCornerShape(50))
                .background(Nocturne.tertiary.copy(alpha = 0.12f + 0.22f * glow.value))
                .border(2.dp, Nocturne.tertiary.copy(alpha = glow.value), RoundedCornerShape(50))
                .clickable(onClickLabel = "Voice recordings", onClick = onRecordingsClick)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_mic),
                contentDescription = null,
                tint = Nocturne.tertiary,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (recordingsCount == 1) "1 Recording" else "$recordingsCount Recordings",
                color = Nocturne.tertiary,
                fontSize = 13.sp,
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF111125)
@Composable
private fun NoteExtrasBarPreview() {
    NoteExtrasBar(recordingsCount = 2, onRecordingsClick = {})
}
