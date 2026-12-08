package com.example.securenotes.features.recent.ui.state

import com.example.securenotes.shared.ui.model.UiNote

sealed class RecentIntention {
    data class EditNote(val note: UiNote) : RecentIntention()
    data class RemoveNote(val note: UiNote, val displayDialog: Boolean = false) : RecentIntention()
    data class ToggleFavorite(val note: UiNote) : RecentIntention()
    data class DuplicateNote(val note: UiNote) : RecentIntention()
    data class ShareNote(val note: UiNote) : RecentIntention()
    data class RenameNote(val note: UiNote, val title: String) : RecentIntention()
}
