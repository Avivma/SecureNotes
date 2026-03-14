package com.example.securenotes.shared.search.ui.state

import com.example.securenotes.shared.search.domain.model.SearchDialogNoteModel

sealed class SearchDialogState {
    object Idle : SearchDialogState()
    data class DisplayNotes(val notes: List<SearchDialogNoteModel>) : SearchDialogState()
}
