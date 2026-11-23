package com.example.securenotes.features.modifynote.ui.components

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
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
    onUndo: () -> Unit = {},
    onUndoStop: () -> Unit = {},
    onRedo: () -> Unit = {},
    onRedoStop: () -> Unit = {},
    onSave: () -> Unit = {},
) {
    val modified by viewData.modified.observeAsState("")
    val isSaveEnabled by viewData.isSaveEnabled.observeAsState(false)
    val canUndo by viewData.canUndo.observeAsState(false)
    val canRedo by viewData.canRedo.observeAsState(false)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 2.dp),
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

        // Undo
        Box(
            modifier = Modifier
                .size(40.dp)
                .pointerInput(canUndo) {
                    if (!canUndo) return@pointerInput
                    detectTapGestures(
                        onPress = {
                            onUndo()
                            tryAwaitRelease()
                            onUndoStop()
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_undo),
                contentDescription = "Undo",
                tint = if (canUndo) Nocturne.onSurfaceVariant else Nocturne.outline.copy(alpha = 0.3f),
            )
        }

        // Redo
        Box(
            modifier = Modifier
                .size(40.dp)
                .pointerInput(canRedo) {
                    if (!canRedo) return@pointerInput
                    detectTapGestures(
                        onPress = {
                            onRedo()
                            tryAwaitRelease()
                            onRedoStop()
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_redo),
                contentDescription = "Redo",
                tint = if (canRedo) Nocturne.onSurfaceVariant else Nocturne.outline.copy(alpha = 0.3f),
            )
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
                content = MutableLiveData(com.example.securenotes.features.modifynote.ui.editor.model.EditorSnapshot.EMPTY),
                isSaveEnabled = MutableLiveData(true),
                canUndo = MutableLiveData(false),
                canRedo = MutableLiveData(false),
                modified = MutableLiveData("2 hours ago"),
                created = MutableLiveData(""),
            ),
        )
    }
}
