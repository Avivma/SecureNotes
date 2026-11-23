package com.example.securenotes.features.modifynote.ui.components.formatting

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.securenotes.shared.ui.theme.Nocturne

/** A formatting button that is highlighted while its format is active. */
@Composable
internal fun FormatIconButton(
    @DrawableRes iconRes: Int,
    contentDescription: String,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconButton(
        onClick = onClick,
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = if (isActive) Nocturne.primary.copy(alpha = 0.2f) else Color.Transparent,
        ),
        modifier = modifier.size(40.dp),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = if (isActive) Nocturne.primary else Nocturne.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}
