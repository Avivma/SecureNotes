package com.example.securenotes.shared.ui.components

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Divider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.securenotes.shared.ui.theme.Nocturne

/** A dropdown menu in the app's dark colors with rounded corners. Fill it with [AppMenuItem]s. */
@Composable
fun AppDropdownMenu(isOpen: Boolean, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    // This Material version takes the menu's background and corners only from the theme.
    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme.copy(
            surface = Nocturne.surfaceContainerHighest,
            surfaceTint = Color.Transparent,
        ),
        shapes = MaterialTheme.shapes.copy(extraSmall = RoundedCornerShape(16.dp)),
    ) {
        DropdownMenu(
            expanded = isOpen,
            onDismissRequest = onDismiss,
            modifier = Modifier.widthIn(min = 200.dp),
            content = content,
        )
    }
}

/** One action of an [AppDropdownMenu]. Choosing it closes the menu first. */
@Composable
fun AppMenuItem(
    label: String,
    icon: Painter,
    onDismiss: () -> Unit,
    color: Color = Nocturne.onSurface,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = { Text(label, color = color, fontSize = 15.sp) },
        leadingIcon = { Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp)) },
        onClick = {
            onDismiss()
            onClick()
        },
    )
}

/** Sets apart what follows: used before an action that loses something, such as Delete. */
@Composable
fun AppMenuDivider() {
    Divider(color = Nocturne.outline.copy(alpha = 0.2f))
}
