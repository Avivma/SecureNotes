package com.example.securenotes.features.allnotes.ui.state

import com.example.securenotes.shared.ui.model.UiNote

sealed class AllNotesState {
    object Loading : AllNotesState()
    data class Display(
        val favoriteNotes: List<UiNote>,
        val regularNotes: List<UiNote>,
    ) : AllNotesState()
}
