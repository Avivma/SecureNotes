package com.example.securenotes.features.modifynote.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.MutableLiveData
import com.example.securenotes.R
import com.example.securenotes.features.modifynote.ui.utils.ModifyNoteViewsManager.ViewData
import com.example.securenotes.shared.ui.theme.Nocturne

@Composable
fun TimeBarSection(
    viewData: ViewData,
    isSearchVisible: Boolean = false,
    onRevealSearch: () -> Unit = {},
    onSave: () -> Unit = {},
) {
    val modified by viewData.modified.observeAsState("")
    val isSaveEnabled by viewData.isSaveEnabled.observeAsState(false)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (modified.isNotEmpty()) {
            Text(
                text = "Last modified: $modified",
                color = Nocturne.outline,
                fontSize = 12.sp,
                letterSpacing = 0.5.sp,
            )
        }
        Spacer(Modifier.weight(1f))

        if (!isSearchVisible) {
            IconButton(onClick = onRevealSearch) {
                Icon(
                    Icons.Default.Search,
                    contentDescription = "Search in note",
                    tint = Nocturne.outline,
                )
            }
        }

        IconButton(
            onClick = onSave,
            enabled = isSaveEnabled,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_save),
                contentDescription = "Save",
                tint = if (isSaveEnabled) Nocturne.onSurfaceVariant else Nocturne.outline.copy(alpha = 0.3f),
            )
        }
    }
}

@Preview(showBackground = true, name = "Time bar")
@Composable
private fun TimeBarPreview() {
    MaterialTheme {
        TimeBarSection(
            viewData = ViewData(
                title = MutableLiveData(""),
                content = MutableLiveData(""),
                isSaveEnabled = MutableLiveData(true),
                canUndo = MutableLiveData(false),
                canRedo = MutableLiveData(false),
                modified = MutableLiveData("2 hours ago"),
                created = MutableLiveData(""),
            ),
        )
    }
}
