package com.example.securenotes.features.modifynote.ui.components

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.MutableLiveData
import com.example.securenotes.R
import com.example.securenotes.features.modifynote.ui.utils.ModifyNoteViewsManager.ViewData

@Composable
fun BottomBarSection(
    viewData: ViewData,
    showMenu: Boolean,
    onMenuDismissed: () -> Unit,
    onSave: () -> Unit,
    onUndo: () -> Unit,
    onUndoStop: () -> Unit,
    onRedo: () -> Unit,
    onRedoStop: () -> Unit,
    onMenuClick: () -> Unit,
    onRevealSearch: () -> Unit,
    onDelete: () -> Unit,
) {
    val isSaveEnabled by viewData.isSaveEnabled.observeAsState(false)
    val canUndo by viewData.canUndo.observeAsState(false)
    val canRedo by viewData.canRedo.observeAsState(false)

    CompositionLocalProvider(LocalContentColor provides Color.White) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Undo button — press triggers continuous undo, release stops it
        IconButton(
            enabled = canUndo,
            modifier = Modifier.pointerInput(canUndo) {
                if (!canUndo) return@pointerInput
                detectTapGestures(
                    onPress = {
                        onUndo()
                        tryAwaitRelease()
                        onUndoStop()
                    },
                )
            },
            onClick = {},
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_undo),
                contentDescription = "Undo",
            )
        }

        // Redo button — press triggers continuous redo, release stops it
        IconButton(
            enabled = canRedo,
            modifier = Modifier.pointerInput(canRedo) {
                if (!canRedo) return@pointerInput
                detectTapGestures(
                    onPress = {
                        onRedo()
                        tryAwaitRelease()
                        onRedoStop()
                    },
                )
            },
            onClick = {},
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_redo),
                contentDescription = "Redo",
            )
        }

        // Save button
        IconButton(enabled = isSaveEnabled, onClick = onSave) {
            Icon(
                painter = painterResource(id = R.drawable.ic_save),
                contentDescription = "Save",
            )
        }

        // Spacer to push menu to the right
        Spacer(modifier = Modifier.weight(1f))

        // Menu button + dropdown
        Box {
            IconButton(onClick = onMenuClick) {
                Icon(Icons.Default.MoreVert, contentDescription = "More options")
            }
            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = onMenuDismissed,
            ) {
                DropdownMenuItem(
                    text = { Text("Search") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    onClick = {
                        onMenuDismissed()
                        onRevealSearch()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Delete") },
                    leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                    onClick = {
                        onMenuDismissed()
                        onDelete()
                    },
                )
            }
        }
    }
    } // CompositionLocalProvider
}

private fun previewViewData(
    canUndo: Boolean = false,
    canRedo: Boolean = false,
    isSaveEnabled: Boolean = false,
) = ViewData(
    title = MutableLiveData(""),
    content = MutableLiveData(com.example.securenotes.features.modifynote.ui.editor.model.EditorSnapshot.EMPTY),
    isSaveEnabled = MutableLiveData(isSaveEnabled),
    canUndo = MutableLiveData(canUndo),
    canRedo = MutableLiveData(canRedo),
    modified = MutableLiveData(""),
    created = MutableLiveData(""),
)

@Preview(showBackground = true, name = "Bottom bar – all disabled")
@Composable
private fun BottomBarDisabledPreview() {
    MaterialTheme {
        BottomBarSection(
            viewData = previewViewData(),
            showMenu = false,
            onMenuDismissed = {},
            onSave = {}, onUndo = {}, onUndoStop = {},
            onRedo = {}, onRedoStop = {}, onMenuClick = {},
            onRevealSearch = {}, onDelete = {},
        )
    }
}

@Preview(showBackground = true, name = "Bottom bar – all enabled")
@Composable
private fun BottomBarEnabledPreview() {
    MaterialTheme {
        BottomBarSection(
            viewData = previewViewData(canUndo = true, canRedo = true, isSaveEnabled = true),
            showMenu = false,
            onMenuDismissed = {},
            onSave = {}, onUndo = {}, onUndoStop = {},
            onRedo = {}, onRedoStop = {}, onMenuClick = {},
            onRevealSearch = {}, onDelete = {},
        )
    }
}

@Preview(showBackground = true, name = "Bottom bar – menu open")
@Composable
private fun BottomBarMenuOpenPreview() {
    MaterialTheme {
        Box {
            BottomBarSection(
                viewData = previewViewData(isSaveEnabled = true),
                showMenu = true,
                onMenuDismissed = {},
                onSave = {}, onUndo = {}, onUndoStop = {},
                onRedo = {}, onRedoStop = {}, onMenuClick = {},
                onRevealSearch = {}, onDelete = {},
            )
        }
    }
}
