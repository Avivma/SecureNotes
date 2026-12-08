package com.example.securenotes.features.allnotes.ui.state

import com.example.securenotes.shared.share.NoteShare
import com.example.securenotes.shared.ui.model.UiNote

sealed class AllNotesEvent {
    data class NavigateToModifyNote(val noteId: Int) : AllNotesEvent()
    data class ShowDeleteConfirmation(val note: UiNote) : AllNotesEvent()
    data class ShowMessage(val message: String) : AllNotesEvent()
    /** Hand the note's text to another app. */
    data class Share(val share: NoteShare) : AllNotesEvent()
}
