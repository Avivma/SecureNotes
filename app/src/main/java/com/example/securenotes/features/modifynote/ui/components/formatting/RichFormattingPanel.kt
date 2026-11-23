package com.example.securenotes.features.modifynote.ui.components.formatting

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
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
 * just above it: paragraph style, strikethrough, clear formatting (inline styles
 * only; the color has its own reset swatch) and text color.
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
                    onClick = { onAction(FormatAction.SetHeading(level)) },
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
            FormatIconButton(
                iconRes = R.drawable.ic_format_clear,
                contentDescription = "Clear bold, italic, underline and strikethrough",
                isActive = false,
                onClick = { onAction(FormatAction.ClearFormatting) },
            )
        }

        Spacer(Modifier.height(12.dp))
        SectionLabel("TEXT COLOR")
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TEXT_COLORS.forEach { argb ->
                ColorSwatch(
                    argb = argb,
                    isSelected = argb == activeState.color,
                    onClick = { onAction(FormatAction.SetColor(argb)) },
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

/** [argb] `null` is the default color, drawn as an empty circle with a cross. */
@Composable
private fun ColorSwatch(argb: Int?, isSelected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(if (argb != null) Color(argb) else Color.Transparent)
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) Nocturne.primary else Nocturne.outline.copy(alpha = 0.5f),
                shape = CircleShape,
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (argb == null) Text(text = "✕", color = Nocturne.onSurfaceVariant, fontSize = 14.sp)
    }
}

/** `null` level is a normal paragraph. */
private val PARAGRAPH_STYLES: List<Pair<HeadingLevel?, String>> = listOf(
    null to "Normal",
    HeadingLevel.H1 to "H1",
    HeadingLevel.H2 to "H2",
)

/** `null` is the default text color. */
private val TEXT_COLORS: List<Int?> = listOf(
    null,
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
