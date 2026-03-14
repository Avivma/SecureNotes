package com.example.securenotes.features.main.ui.state

import com.example.securenotes.features.main.ui.model.UiNote

sealed class MainEvent {
    data class NavigateToModifyNote(val noteId: Int) : MainEvent()
    object NavigateToSearch : MainEvent()
    data class ShowDeleteConfirmation(val note: UiNote) : MainEvent()
    data class ShowMessage(val message: String) : MainEvent()
}
