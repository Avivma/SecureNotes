package com.example.securenotes.features.modifynote.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.MutableLiveData
import com.example.securenotes.features.modifynote.ui.utils.ModifyNoteViewsManager.ViewData

@Composable
fun TimeBarSection(viewData: ViewData) {
    val modified by viewData.modified.observeAsState("")
    val created by viewData.created.observeAsState("")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        if (modified.isNotEmpty()) {
            Text(
                text = "Modified: $modified",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.7f),
            )
        }
        if (modified.isNotEmpty() && created.isNotEmpty()) {
            Spacer(Modifier.width(16.dp))
        }
        if (created.isNotEmpty()) {
            Text(
                text = "Created: $created",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.7f),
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
                isSaveEnabled = MutableLiveData(false),
                canUndo = MutableLiveData(false),
                canRedo = MutableLiveData(false),
                modified = MutableLiveData("14.3.26, 10:30"),
                created = MutableLiveData("1.1.26, 9:00"),
            ),
        )
    }
}
