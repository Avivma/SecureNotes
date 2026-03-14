package com.example.securenotes.features.main.ui.state

import com.example.securenotes.features.main.ui.model.UiNote

sealed class MainState {
    object Loading : MainState()
    data class DisplayNotes(val notes: List<UiNote>) : MainState()
}
