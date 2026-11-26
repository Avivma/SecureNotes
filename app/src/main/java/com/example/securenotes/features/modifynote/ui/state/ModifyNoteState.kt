package com.example.securenotes.features.modifynote.ui.state

import com.example.securenotes.shared.utils.Consts

data class ModifyNoteUiState(
    val isSearchBarVisible: Boolean = false,
    val showDeleteDialog: Boolean = false,
    /** The note's id in the database; [Consts.NO_ID] while a new note was not saved yet. */
    val noteId: Int = Consts.NO_ID,
)
