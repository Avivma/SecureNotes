package com.example.securenotes.features.recent.ui.state

import com.example.securenotes.shared.share.NoteShare
import com.example.securenotes.shared.ui.model.UiNote

sealed class RecentEvent {
    data class NavigateToModifyNote(val noteId: Int) : RecentEvent()
    data class ShowDeleteConfirmation(val note: UiNote) : RecentEvent()
    data class ShowMessage(val message: String) : RecentEvent()
    /** Hand the note's text to another app. */
    data class Share(val share: NoteShare) : RecentEvent()
}
