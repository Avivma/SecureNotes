package com.example.securenotes.features.modifynote.ui.components

import androidx.compose.foundation.background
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.securenotes.R
import com.example.securenotes.shared.ui.theme.Nocturne

/**
 * A chip above the note's text saying how many voice recordings the note has.
 * Tapping it opens the screen with them. Nothing is shown for a note without recordings.
 */
@Composable
fun NoteExtrasBar(
    recordingsCount: Int,
    onRecordingsClick: () -> Unit,
) {
    if (recordingsCount == 0) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(Nocturne.tertiary.copy(alpha = 0.12f))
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
                text = if (recordingsCount == 1) "1 recording" else "$recordingsCount recordings",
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
