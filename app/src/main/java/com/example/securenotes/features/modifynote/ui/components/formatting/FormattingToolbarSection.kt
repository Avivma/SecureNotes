package com.example.securenotes.features.modifynote.ui.components.formatting

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.securenotes.R
import com.example.securenotes.features.modifynote.ui.editor.model.FormatAction
import com.example.securenotes.features.modifynote.ui.editor.model.FormattingActiveState
import com.example.securenotes.features.modifynote.ui.editor.model.HeadingLevel
import com.example.securenotes.features.modifynote.ui.editor.model.InlineStyle
import com.example.securenotes.features.modifynote.ui.editor.model.ListType
import com.example.securenotes.features.recordings.ui.components.asClock
import com.example.securenotes.shared.ui.theme.Nocturne

/**
 * The formatting bar docked above the keyboard: bold, italic, underline, the two
 * list kinds, and an "Aa" button that opens [RichFormattingPanel] for everything
 * else. Options picked in the panel are shown next to "Aa" while they are active,
 * as chips that turn the option off when tapped.
 *
 * At its right end is a mic: it records, and the recording is shown inside the
 * text. While that recording runs the bar turns into the recording bar: the
 * running clock, Stop (keep it) and X (throw it away).
 */
@Composable
fun FormattingToolbarSection(
    activeState: FormattingActiveState,
    isRichPanelOpen: Boolean,
    onAction: (FormatAction) -> Unit,
    onRichPanelOpenChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    isRecording: Boolean = false,
    recordingElapsedMs: Long = 0L,
    onRecord: () -> Unit = {},
    onStopRecording: () -> Unit = {},
    onCancelRecording: () -> Unit = {},
) {
    if (isRecording) {
        RecordingBar(recordingElapsedMs, onStopRecording, onCancelRecording, modifier)
        return
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Nocturne.surfaceContainer)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        INLINE_BUTTONS.forEach { (style, icon, label) ->
            FormatIconButton(
                iconRes = icon,
                contentDescription = label,
                isActive = activeState.isActive(style),
                onClick = { onAction(FormatAction.ToggleInline(style)) },
            )
        }
        Divider()
        LIST_BUTTONS.forEach { (type, icon, label) ->
            FormatIconButton(
                iconRes = icon,
                contentDescription = label,
                isActive = activeState.list == type,
                onClick = { onAction(FormatAction.ToggleList(type)) },
            )
        }
        // Takes the free space and scrolls if all three chips do not fit.
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            ActiveRichOptions(activeState = activeState, onAction = onAction)
        }
        FormatIconButton(
            iconRes = R.drawable.ic_text_format,
            contentDescription = "More formatting",
            isActive = isRichPanelOpen,
            onClick = { onRichPanelOpenChange(!isRichPanelOpen) },
        )
        FormatIconButton(
            iconRes = R.drawable.ic_mic,
            contentDescription = "Record into the text",
            isActive = false,
            onClick = onRecord,
        )
    }
}

/** The bar while a recording for the text runs. Same words and colours as the Record button of the recordings screen. */
@Composable
private fun RecordingBar(
    elapsedMs: Long,
    onStop: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val recordingRed = Color(0xFFE5484D)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Nocturne.surfaceContainer)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .padding(start = 10.dp, end = 10.dp)
                .size(10.dp)
                .background(recordingRed, CircleShape),
        )
        Text(elapsedMs.asClock(), color = recordingRed, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        Text(
            "Recording",
            color = Nocturne.onSurfaceVariant,
            fontSize = 14.sp,
            modifier = Modifier
                .weight(1f)
                .padding(start = 10.dp),
        )
        Row(
            modifier = Modifier
                .height(40.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(recordingRed)
                .clickable(onClick = onStop)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_stop),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp),
            )
            Text("Stop", color = Color.White, fontSize = 14.sp, modifier = Modifier.padding(start = 6.dp))
        }
        IconButton(onClick = onCancel, modifier = Modifier.size(40.dp)) {
            Icon(
                painter = painterResource(R.drawable.ic_close_small),
                contentDescription = "Cancel recording",
                tint = Nocturne.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/**
 * One chip per active panel-only option (heading, strikethrough, color). Each
 * chip has a small "x": tapping the chip turns that option off.
 */
@Composable
private fun ActiveRichOptions(activeState: FormattingActiveState, onAction: (FormatAction) -> Unit) {
    val heading = activeState.heading
    val isStrikethrough = activeState.isActive(InlineStyle.STRIKETHROUGH)
    val color = activeState.color
    if (heading == null && !isStrikethrough && color == null) return

    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (heading != null) {
            ActiveOptionChip(
                resetDescription = "Remove ${heading.label}",
                onReset = { onAction(FormatAction.SetHeading(null)) },
            ) {
                Text(
                    text = heading.label,
                    color = Nocturne.primary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        if (isStrikethrough) {
            ActiveOptionChip(
                resetDescription = "Remove strikethrough",
                onReset = { onAction(FormatAction.ToggleInline(InlineStyle.STRIKETHROUGH)) },
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_format_strikethrough),
                    contentDescription = null,
                    tint = Nocturne.primary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        if (color != null) {
            ActiveOptionChip(
                resetDescription = "Remove text color",
                onReset = { onAction(FormatAction.SetColor(null)) },
            ) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(Color(color)),
                )
            }
        }
    }
}

@Composable
private fun ActiveOptionChip(
    resetDescription: String,
    onReset: () -> Unit,
    content: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Nocturne.primary.copy(alpha = 0.12f))
            .clickable(onClick = onReset)
            .semantics(mergeDescendants = true) { contentDescription = resetDescription }
            .padding(start = 6.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        content()
        Icon(
            painter = painterResource(R.drawable.ic_close_small),
            contentDescription = null,
            tint = Nocturne.onSurfaceVariant,
            modifier = Modifier.size(12.dp),
        )
    }
}

private val HeadingLevel.label: String
    get() = when (this) {
        HeadingLevel.H1 -> "H1"
        HeadingLevel.H2 -> "H2"
    }

@Composable
private fun Divider() {
    Box(
        modifier = Modifier
            .padding(horizontal = 6.dp)
            .width(1.dp)
            .height(20.dp)
            .background(Nocturne.outline.copy(alpha = 0.4f)),
    )
}

private val INLINE_BUTTONS = listOf(
    Triple(InlineStyle.BOLD, R.drawable.ic_format_bold, "Bold"),
    Triple(InlineStyle.ITALIC, R.drawable.ic_format_italic, "Italic"),
    Triple(InlineStyle.UNDERLINE, R.drawable.ic_format_underlined, "Underline"),
)

private val LIST_BUTTONS = listOf(
    Triple(ListType.BULLET, R.drawable.ic_format_list_bulleted, "Bullet list"),
    Triple(ListType.ORDERED, R.drawable.ic_format_list_numbered, "Numbered list"),
)

@Preview(showBackground = true)
@Composable
private fun FormattingToolbarPreview() {
    FormattingToolbarSection(
        activeState = FormattingActiveState(
            inlineStyles = setOf(InlineStyle.BOLD, InlineStyle.STRIKETHROUGH),
            color = 0xFF51CF66.toInt(),
            heading = HeadingLevel.H1,
            list = ListType.BULLET,
        ),
        isRichPanelOpen = false,
        onAction = {},
        onRichPanelOpenChange = {},
    )
}

@Preview(showBackground = true)
@Composable
private fun FormattingToolbarRecordingPreview() {
    FormattingToolbarSection(
        activeState = FormattingActiveState(),
        isRichPanelOpen = false,
        onAction = {},
        onRichPanelOpenChange = {},
        isRecording = true,
        recordingElapsedMs = 42_000L,
    )
}
