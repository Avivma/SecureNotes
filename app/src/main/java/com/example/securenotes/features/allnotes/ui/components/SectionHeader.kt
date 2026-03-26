package com.example.securenotes.features.allnotes.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.securenotes.shared.ui.theme.Nocturne

@Composable
fun SectionHeader(title: String, isFavorites: Boolean = false) {
    val color = if (isFavorites) Nocturne.tertiary else Nocturne.outline

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title.uppercase(),
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp,
        )
        Spacer(Modifier.width(12.dp))
        Spacer(
            Modifier
                .weight(1f)
                .height(1.dp)
                .background(Nocturne.outlineVariant.copy(alpha = if (isFavorites) 0.2f else 0.1f))
        )
    }
}
