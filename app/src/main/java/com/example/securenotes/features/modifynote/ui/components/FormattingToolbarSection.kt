package com.example.securenotes.features.modifynote.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.securenotes.R
import com.example.securenotes.features.modifynote.ui.utils.FormattingActiveState
import com.example.securenotes.shared.ui.theme.Nocturne

/**
 * Inline formatting toolbar shown above the keyboard while the content editor
 * has focus. Buttons read from [activeState] to highlight the formats currently
 * applied at the cursor.
 */
@Composable
fun FormattingToolbarSection(
    activeState: FormattingActiveState,
    onBoldClick: () -> Unit,
    onItalicClick: () -> Unit,
    onUnderlineClick: () -> Unit,
    onStrikethroughClick: () -> Unit,
    onH1Click: () -> Unit,
    onH2Click: () -> Unit,
    onBulletClick: () -> Unit,
    onNumberedClick: () -> Unit,
    onColorClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Nocturne.surfaceContainer)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FormatButton(
            iconRes = R.drawable.ic_format_bold,
            contentDescription = "Bold",
            isActive = activeState.bold,
            onClick = onBoldClick,
        )
        Spacer(Modifier.width(4.dp))
        FormatButton(
            iconRes = R.drawable.ic_format_italic,
            contentDescription = "Italic",
            isActive = activeState.italic,
            onClick = onItalicClick,
        )
        Spacer(Modifier.width(4.dp))
        FormatButton(
            iconRes = R.drawable.ic_format_underlined,
            contentDescription = "Underline",
            isActive = activeState.underline,
            onClick = onUnderlineClick,
        )
        Spacer(Modifier.width(4.dp))
        FormatButton(
            iconRes = R.drawable.ic_format_strikethrough,
            contentDescription = "Strikethrough",
            isActive = activeState.strikethrough,
            onClick = onStrikethroughClick,
        )
        Spacer(Modifier.width(4.dp))
        FormatButton(
            iconRes = R.drawable.ic_format_h1,
            contentDescription = "Heading 1",
            isActive = activeState.h1,
            onClick = onH1Click,
        )
        Spacer(Modifier.width(4.dp))
        FormatButton(
            iconRes = R.drawable.ic_format_h2,
            contentDescription = "Heading 2",
            isActive = activeState.h2,
            onClick = onH2Click,
        )
        Spacer(Modifier.width(4.dp))
        FormatButton(
            iconRes = R.drawable.ic_format_list_bulleted,
            contentDescription = "Bullet list",
            isActive = activeState.bullet,
            onClick = onBulletClick,
        )
        Spacer(Modifier.width(4.dp))
        FormatButton(
            iconRes = R.drawable.ic_format_list_numbered,
            contentDescription = "Numbered list",
            isActive = activeState.ordered,
            onClick = onNumberedClick,
        )
        Spacer(Modifier.width(4.dp))
        ColorButton(
            currentColor = activeState.color,
            onClick = onColorClick,
        )
        Spacer(Modifier.width(4.dp))
        FormatButton(
            iconRes = R.drawable.ic_more_horiz,
            contentDescription = "More formatting options",
            isActive = false,
            onClick = onMoreClick,
        )
    }
}

@Composable
private fun FormatButton(
    iconRes: Int,
    contentDescription: String,
    isActive: Boolean,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = if (isActive) Nocturne.primary.copy(alpha = 0.2f) else Color.Transparent,
        ),
        modifier = Modifier.size(40.dp),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = if (isActive) Nocturne.primary else Nocturne.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

/**
 * Color button: shows the standard "A" color icon, with a small color swatch
 * underneath when a color is active. Tapping opens the color picker modal.
 */
@Composable
private fun ColorButton(
    currentColor: Int?,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier.size(40.dp),
        contentAlignment = Alignment.Center,
    ) {
        IconButton(
            onClick = onClick,
            colors = IconButtonDefaults.iconButtonColors(
                containerColor = if (currentColor != null) Nocturne.primary.copy(alpha = 0.15f) else Color.Transparent,
            ),
            modifier = Modifier.size(40.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_format_color_text),
                contentDescription = "Text color",
                tint = if (currentColor != null) Color(currentColor) else Nocturne.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
        if (currentColor != null) {
            // Tiny swatch indicator at the bottom of the button.
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 4.dp)
                    .size(width = 14.dp, height = 3.dp)
                    .clip(CircleShape)
                    .background(Color(currentColor)),
            )
        }
    }
}
