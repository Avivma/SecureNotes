package com.example.securenotes.features.modifynote.ui.compose.screens

import android.widget.EditText
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.paint
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.MutableLiveData
import com.example.securenotes.R
import com.example.securenotes.features.modifynote.ui.state.ModifyNoteUiState
import com.example.securenotes.features.modifynote.ui.utils.ModifyNoteViewsManager.ViewData

data class ModifyNoteActions(
    val onUndo: () -> Unit,
    val onUndoStop: () -> Unit,
    val onRedo: () -> Unit,
    val onRedoStop: () -> Unit,
    val onSave: () -> Unit,
    val onMenuClick: () -> Unit,
    val onSearch: (String) -> Unit,
    val onSearchNext: () -> Unit,
    val onSearchPrev: () -> Unit,
    val onCancelSearch: () -> Unit,
    val onClearSearch: () -> Unit,
    val onRevealSearch: () -> Unit,
    val onDelete: () -> Unit,
    val onTitleChanged: (String) -> Unit,
    val onContentChanged: (String) -> Unit,
    val onTitleFocused: () -> Unit,
    val onContentFocused: () -> Unit,
    val onTitleEditTextReady: (EditText) -> Unit,
    val onContentEditTextReady: (EditText) -> Unit,
)

@Composable
fun DisplayModifyNoteScreen(
    viewData: ViewData,
    state: ModifyNoteUiState,
    showMenu: Boolean,
    onMenuDismissed: () -> Unit,
    searchMatchText: String,
    showSearchNav: Boolean,
    actions: ModifyNoteActions,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .paint(
                painter = painterResource(id = R.drawable.bg_notebook_dark),
                contentScale = ContentScale.FillBounds
            )
            .padding(top = 16.dp)
            .imePadding()
    ) {
        if (state.isSearchBarVisible) {
            SearchBarSection(
                searchMatchText = searchMatchText,
                showSearchNav = showSearchNav,
                onSearch = actions.onSearch,
                onSearchNext = actions.onSearchNext,
                onSearchPrev = actions.onSearchPrev,
                onCancelSearch = actions.onCancelSearch,
                onClearSearch = actions.onClearSearch,
            )
        }

        NoteEditorSection(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 16.dp),
            viewData = viewData,
            onTitleChanged = actions.onTitleChanged,
            onContentChanged = actions.onContentChanged,
            onTitleFocused = actions.onTitleFocused,
            onContentFocused = actions.onContentFocused,
            onTitleEditTextReady = actions.onTitleEditTextReady,
            onContentEditTextReady = actions.onContentEditTextReady,
        )

        TimeBarSection(viewData = viewData)

        BottomBarSection(
            viewData = viewData,
            showMenu = showMenu,
            onMenuDismissed = onMenuDismissed,
            onSave = actions.onSave,
            onUndo = actions.onUndo,
            onUndoStop = actions.onUndoStop,
            onRedo = actions.onRedo,
            onRedoStop = actions.onRedoStop,
            onMenuClick = actions.onMenuClick,
            onRevealSearch = actions.onRevealSearch,
            onDelete = actions.onDelete,
        )
    }
}

private fun previewViewData() = ViewData(
    title = MutableLiveData("My note title"),
    content = MutableLiveData("Some content here..."),
    isSaveEnabled = MutableLiveData(true),
    canUndo = MutableLiveData(true),
    canRedo = MutableLiveData(false),
    modified = MutableLiveData("14.3.26, 10:30"),
    created = MutableLiveData("1.1.26, 9:00"),
)

private val noopActions = ModifyNoteActions(
    onUndo = {}, onUndoStop = {}, onRedo = {}, onRedoStop = {},
    onSave = {}, onMenuClick = {}, onSearch = {}, onSearchNext = {},
    onSearchPrev = {}, onCancelSearch = {}, onClearSearch = {},
    onRevealSearch = {}, onDelete = {},
    onTitleChanged = {}, onContentChanged = {},
    onTitleFocused = {}, onContentFocused = {},
    onTitleEditTextReady = {}, onContentEditTextReady = {},
)

@Preview(showBackground = true, name = "Modify note – editor")
@Composable
private fun DisplayModifyNoteEditorPreview() {
    MaterialTheme {
        DisplayModifyNoteScreen(
            viewData = previewViewData(),
            state = ModifyNoteUiState(),
            showMenu = false,
            onMenuDismissed = {},
            searchMatchText = "",
            showSearchNav = false,
            actions = noopActions,
        )
    }
}

@Preview(showBackground = true, name = "Modify note – search bar open")
@Composable
private fun DisplayModifyNoteSearchOpenPreview() {
    MaterialTheme {
        DisplayModifyNoteScreen(
            viewData = previewViewData(),
            state = ModifyNoteUiState(isSearchBarVisible = true),
            showMenu = false,
            onMenuDismissed = {},
            searchMatchText = "2/4",
            showSearchNav = true,
            actions = noopActions,
        )
    }
}
