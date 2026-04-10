package com.example.securenotes.features.modifynote.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.securenotes.R
import com.example.securenotes.shared.ui.theme.Nocturne

/**
 * Preset color palette for the formatting color picker. Includes a "default"
 * (`null`) entry that removes any color span from the selection.
 */
private val PRESET_COLORS: List<Int?> = listOf(
    null,                  // Default — clears the color
    0xFFCDBDFF.toInt(),    // Lavender (Nocturne primary)
    0xFF00DAF3.toInt(),    // Cyan (Nocturne tertiary)
    0xFFFFD54F.toInt(),    // Amber
    0xFFFFA94D.toInt(),    // Orange
    0xFFFF6B6B.toInt(),    // Red
    0xFF51CF66.toInt(),    // Green
    0xFFFFFFFF.toInt(),    // White
)

/**
 * Bottom-sheet modal containing the color picker and the "clear formatting"
 * action. Tapping any swatch applies the color (or clears it for the default
 * entry) and dismisses.
 */
@Composable
fun FormattingMoreModal(
    currentColor: Int?,
    onColorSelected: (Int?) -> Unit,
    onClearFormatting: () -> Unit,
    onDismiss: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
            .clickable(onClick = onDismiss),
    ) {
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                ) {},
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            color = Nocturne.surfaceContainerHigh,
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text(
                    text = "Formatting",
                    color = Nocturne.onSurface,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(16.dp))

                Text(
                    text = "TEXT COLOR",
                    color = Nocturne.outline,
                    fontSize = 12.sp,
                    letterSpacing = 1.sp,
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PRESET_COLORS.forEach { argb ->
                        ColorSwatch(
                            argb = argb,
                            isSelected = (argb == currentColor) || (argb == null && currentColor == null),
                            onClick = {
                                onColorSelected(argb)
                                onDismiss()
                            },
                        )
                    }
                }

                Spacer(Modifier.height(20.dp))
                Text(
                    text = "ACTIONS",
                    color = Nocturne.outline,
                    fontSize = 12.sp,
                    letterSpacing = 1.sp,
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            onClearFormatting()
                            onDismiss()
                        }
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_format_clear),
                        contentDescription = null,
                        tint = Nocturne.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.size(12.dp))
                    Text(
                        text = "Clear formatting",
                        color = Nocturne.onSurface,
                        fontSize = 14.sp,
                    )
                }

                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun ColorSwatch(
    argb: Int?,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val swatchColor = if (argb != null) Color(argb) else Color.Transparent
    val borderColor = if (isSelected) Nocturne.primary else Nocturne.outline.copy(alpha = 0.5f)
    val borderWidth = if (isSelected) 2.dp else 1.dp

    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(swatchColor)
            .border(borderWidth, borderColor, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (argb == null) {
            // "Default / clear color" indicator: a slash through the empty circle.
            Text(
                text = "✕",
                color = Nocturne.onSurfaceVariant,
                fontSize = 14.sp,
            )
        }
    }
}
