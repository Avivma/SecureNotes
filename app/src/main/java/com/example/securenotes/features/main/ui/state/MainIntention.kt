package com.example.securenotes.features.main.ui.state

import com.example.securenotes.features.main.ui.model.UiNote

sealed class MainIntention {
    object AddNote : MainIntention()
    data class EditNote(val note: UiNote) : MainIntention()
    data class RemoveNote(val note: UiNote, val displayDialog: Boolean = false) : MainIntention()
    object OpenSearch : MainIntention()
    data class Reorder(val noteIds: List<Int>) : MainIntention()
}
