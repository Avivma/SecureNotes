package com.example.securenotes.features.modifynote.ui.components.formatting

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.securenotes.R
import com.example.securenotes.features.modifynote.ui.editor.model.FormatAction
import com.example.securenotes.features.modifynote.ui.editor.model.FormattingActiveState
import com.example.securenotes.features.modifynote.ui.editor.model.HeadingLevel
import com.example.securenotes.features.modifynote.ui.editor.model.InlineStyle
import com.example.securenotes.shared.ui.theme.Nocturne

/**
 * The extra formatting options, opened from the toolbar's "Aa" button and shown
 * just above it: heading, strikethrough and text color. Each one is a toggle:
 * picking the heading or the color that is on turns it off.
 * Picking an option closes it; the toolbar then shows what is active next to "Aa".
 */
@Composable
fun RichFormattingPanel(
    activeState: FormattingActiveState,
    onAction: (FormatAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Nocturne.surfaceContainerHigh)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        SectionLabel("TEXT STYLE")
        Row(verticalAlignment = Alignment.CenterVertically) {
            PARAGRAPH_STYLES.forEach { (level, label) ->
                ParagraphStyleChip(
                    label = label,
                    isSelected = activeState.heading == level,
                    onClick = { onAction(FormatAction.SetHeading(level.takeUnless { it == activeState.heading })) },
                )
                Spacer(Modifier.size(8.dp))
            }
            Spacer(Modifier.weight(1f))
            FormatIconButton(
                iconRes = R.drawable.ic_format_strikethrough,
                contentDescription = "Strikethrough",
                isActive = activeState.isActive(InlineStyle.STRIKETHROUGH),
                onClick = { onAction(FormatAction.ToggleInline(InlineStyle.STRIKETHROUGH)) },
            )
        }

        Spacer(Modifier.height(12.dp))
        SectionLabel("TEXT COLOR")
        // All the colors are in view at once, spread over the width.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TEXT_COLORS.forEach { argb ->
                ColorSwatch(
                    argb = argb,
                    isSelected = argb == activeState.color,
                    onClick = { onAction(FormatAction.SetColor(argb.takeUnless { it == activeState.color })) },
                )
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text = text, color = Nocturne.outline, fontSize = 11.sp, letterSpacing = 1.sp)
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun ParagraphStyleChip(label: String, isSelected: Boolean, onClick: () -> Unit) {
    Text(
        text = label,
        color = if (isSelected) Nocturne.primary else Nocturne.onSurfaceVariant,
        fontSize = 14.sp,
        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (isSelected) Nocturne.primary.copy(alpha = 0.2f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    )
}

/**
 * The chosen color stands out in three ways: a bright ring around it with a
 * gap, a check mark on it, and a larger circle. Tapping it again turns it off.
 */
@Composable
private fun ColorSwatch(argb: Int, isSelected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = "Text color" }
            .then(if (isSelected) Modifier.border(2.5.dp, Nocturne.onSurface, CircleShape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(if (isSelected) 30.dp else 28.dp)
                .background(Color(argb), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (isSelected) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = null,
                    tint = Nocturne.surface,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

private val PARAGRAPH_STYLES: List<Pair<HeadingLevel, String>> = listOf(
    HeadingLevel.H1 to "H1",
    HeadingLevel.H2 to "H2",
)

private val TEXT_COLORS: List<Int> = listOf(
    0xFFCDBDFF.toInt(), // Lavender (Nocturne primary)
    0xFF00DAF3.toInt(), // Cyan (Nocturne tertiary)
    0xFFFFD54F.toInt(), // Amber
    0xFFFFA94D.toInt(), // Orange
    0xFFFF6B6B.toInt(), // Red
    0xFF51CF66.toInt(), // Green
    0xFFFFFFFF.toInt(), // White
)

@Preview(showBackground = true)
@Composable
private fun RichFormattingPanelPreview() {
    RichFormattingPanel(
        activeState = FormattingActiveState(heading = HeadingLevel.H1, color = 0xFFFF6B6B.toInt()),
        onAction = {},
    )
}
