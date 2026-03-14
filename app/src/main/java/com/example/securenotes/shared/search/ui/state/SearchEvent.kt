package com.example.securenotes.shared.search.ui.state

sealed class SearchEvent {
    data class NavigateToModifyNote(val noteId: Int, val searchText: String) : SearchEvent()
    data class ShowMessage(val message: String) : SearchEvent()
}
