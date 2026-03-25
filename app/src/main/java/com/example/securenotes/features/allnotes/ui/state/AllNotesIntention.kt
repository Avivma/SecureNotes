package com.example.securenotes.features.allnotes.ui.state

import com.example.securenotes.shared.ui.model.UiNote

sealed class AllNotesIntention {
    data class EditNote(val note: UiNote) : AllNotesIntention()
    data class RemoveNote(val note: UiNote, val displayDialog: Boolean = false) : AllNotesIntention()
    data class ToggleFavorite(val note: UiNote) : AllNotesIntention()
    data class ReorderFavorites(val noteIds: List<Int>) : AllNotesIntention()
    data class ReorderRegular(val noteIds: List<Int>) : AllNotesIntention()
}
