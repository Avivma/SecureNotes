package com.example.securenotes.features.recent.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.securenotes.core.di.IODispatcher
import com.example.securenotes.core.utils.L
import com.example.securenotes.features.recent.domain.usecase.ObserveRecentNotesUseCase
import com.example.securenotes.features.recent.ui.state.RecentEvent
import com.example.securenotes.features.recent.ui.state.RecentIntention
import com.example.securenotes.features.recent.ui.state.RecentState
import com.example.securenotes.shared.domain.usecase.DuplicateNoteUseCase
import com.example.securenotes.shared.share.GetNoteShareUseCase
import com.example.securenotes.shared.share.NOTHING_TO_SHARE
import com.example.securenotes.shared.domain.usecase.RenameNoteUseCase
import com.example.securenotes.shared.domain.usecase.ToggleFavoriteUseCase
import com.example.securenotes.shared.removenote.domain.usecase.RemoveNoteUseCase
import com.example.securenotes.shared.ui.model.UiNote
import com.example.securenotes.shared.ui.model.UiNoteConverter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RecentViewModel @Inject constructor(
    @IODispatcher private val ioDispatcher: CoroutineDispatcher,
    private val observeRecentNotesUseCase: ObserveRecentNotesUseCase,
    private val toggleFavoriteUseCase: ToggleFavoriteUseCase,
    private val duplicateNoteUseCase: DuplicateNoteUseCase,
    private val getNoteShareUseCase: GetNoteShareUseCase,
    private val renameNoteUseCase: RenameNoteUseCase,
    private val removeNoteUseCase: RemoveNoteUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow<RecentState>(RecentState.Loading)
    val state: StateFlow<RecentState> = _state.asStateFlow()

    private val _event = MutableSharedFlow<RecentEvent>(extraBufferCapacity = 1)
    val event: SharedFlow<RecentEvent> = _event.asSharedFlow()

    init {
        viewModelScope.launch(ioDispatcher) {
            observeRecentNotesUseCase()
                .map { notes -> notes.map(UiNoteConverter::fromNoteModel) }
                .collect { recentNotes ->
                    L.i("$TAG - recent notes updated: ${recentNotes.size}")
                    _state.value = RecentState.Display(notes = recentNotes)
                }
        }
    }

    fun action(intention: RecentIntention) {
        viewModelScope.launch(ioDispatcher) {
            when (intention) {
                is RecentIntention.EditNote -> _event.emit(RecentEvent.NavigateToModifyNote(intention.note.id))
                is RecentIntention.RemoveNote -> removeNote(intention.note, intention.displayDialog)
                is RecentIntention.ToggleFavorite -> toggleFavoriteUseCase(intention.note.id, !intention.note.isFavorite)
                is RecentIntention.RenameNote -> {
                    val renamed = renameNoteUseCase(intention.note.id, intention.title)
                    if (!renamed) _event.emit(RecentEvent.ShowMessage("Failed to rename note"))
                }
                is RecentIntention.ShareNote -> {
                    val share = getNoteShareUseCase(intention.note.id)
                    _event.emit(if (share == null) RecentEvent.ShowMessage(NOTHING_TO_SHARE) else RecentEvent.Share(share))
                }
                is RecentIntention.DuplicateNote -> {
                    val duplicated = duplicateNoteUseCase(intention.note.id)
                    _event.emit(RecentEvent.ShowMessage(if (duplicated) "Note duplicated" else "Failed to duplicate note"))
                }
            }
        }
    }

    private suspend fun removeNote(note: UiNote, displayDialog: Boolean) {
        if (displayDialog) {
            _event.emit(RecentEvent.ShowDeleteConfirmation(note))
            return
        }
        val noteRemoved = removeNoteUseCase(note.id)
        if (!noteRemoved) {
            L.e("$TAG - Failed to remove note with id: ${note.id}")
            _event.emit(RecentEvent.ShowMessage("Failed to remove note"))
            return
        }
        val msg = if (note.title.isEmpty()) "Note removed" else "Note \"${note.title}\" removed successfully"
        _event.emit(RecentEvent.ShowMessage(msg))
    }

    companion object {
        private const val TAG = "RecentViewModel"
    }
}
