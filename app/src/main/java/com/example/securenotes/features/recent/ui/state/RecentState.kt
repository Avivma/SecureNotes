package com.example.securenotes.features.recent.ui.state

import com.example.securenotes.shared.ui.model.UiNote

sealed class RecentState {
    object Loading : RecentState()
    data class Display(val notes: List<UiNote>) : RecentState()
}
