package com.example.securenotes.features.allnotes.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.securenotes.core.di.IODispatcher
import com.example.securenotes.core.utils.L
import com.example.securenotes.features.allnotes.domain.usecase.ObserveAllNotesUseCase
import com.example.securenotes.features.allnotes.domain.usecase.ReorderNotesUseCase
import com.example.securenotes.features.allnotes.ui.state.AllNotesEvent
import com.example.securenotes.features.allnotes.ui.state.AllNotesIntention
import com.example.securenotes.features.allnotes.ui.state.AllNotesState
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
class AllNotesViewModel @Inject constructor(
    @IODispatcher private val ioDispatcher: CoroutineDispatcher,
    private val observeAllNotesUseCase: ObserveAllNotesUseCase,
    private val reorderNotesUseCase: ReorderNotesUseCase,
    private val toggleFavoriteUseCase: ToggleFavoriteUseCase,
    private val duplicateNoteUseCase: DuplicateNoteUseCase,
    private val getNoteShareUseCase: GetNoteShareUseCase,
    private val renameNoteUseCase: RenameNoteUseCase,
    private val removeNoteUseCase: RemoveNoteUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow<AllNotesState>(AllNotesState.Loading)
    val state: StateFlow<AllNotesState> = _state.asStateFlow()

    private val _event = MutableSharedFlow<AllNotesEvent>(extraBufferCapacity = 1)
    val event: SharedFlow<AllNotesEvent> = _event.asSharedFlow()

    init {
        viewModelScope.launch(ioDispatcher) {
            observeAllNotesUseCase()
                .map { notes -> notes.map(UiNoteConverter::fromNoteModel) }
                .collect { allNotes ->
                    L.i("$TAG - notes updated: ${allNotes.size}")
                    _state.value = AllNotesState.Display(
                        favoriteNotes = allNotes.filter { it.isFavorite },
                        regularNotes = allNotes.filter { !it.isFavorite },
                    )
                }
        }
    }

    fun action(intention: AllNotesIntention) {
        viewModelScope.launch(ioDispatcher) {
            when (intention) {
                is AllNotesIntention.EditNote -> _event.emit(AllNotesEvent.NavigateToModifyNote(intention.note.id))
                is AllNotesIntention.RemoveNote -> removeNote(intention.note, intention.displayDialog)
                is AllNotesIntention.ToggleFavorite -> toggleFavoriteUseCase(intention.note.id, !intention.note.isFavorite)
                is AllNotesIntention.RenameNote -> {
                    val renamed = renameNoteUseCase(intention.note.id, intention.title)
                    if (!renamed) _event.emit(AllNotesEvent.ShowMessage("Failed to rename note"))
                }
                is AllNotesIntention.ShareNote -> {
                    val share = getNoteShareUseCase(intention.note.id)
                    _event.emit(if (share == null) AllNotesEvent.ShowMessage(NOTHING_TO_SHARE) else AllNotesEvent.Share(share))
                }
                is AllNotesIntention.DuplicateNote -> {
                    val duplicated = duplicateNoteUseCase(intention.note.id)
                    _event.emit(AllNotesEvent.ShowMessage(if (duplicated) "Note duplicated" else "Failed to duplicate note"))
                }
                is AllNotesIntention.ReorderFavorites -> reorderNotesUseCase(intention.noteIds)
                is AllNotesIntention.ReorderRegular -> reorderNotesUseCase(intention.noteIds)
            }
        }
    }

    private suspend fun removeNote(note: UiNote, displayDialog: Boolean) {
        if (displayDialog) {
            _event.emit(AllNotesEvent.ShowDeleteConfirmation(note))
            return
        }
        val noteRemoved = removeNoteUseCase(note.id)
        if (!noteRemoved) {
            L.e("$TAG - Failed to remove note with id: ${note.id}")
            _event.emit(AllNotesEvent.ShowMessage("Failed to remove note"))
            return
        }
        val msg = if (note.title.isEmpty()) "Note removed" else "Note \"${note.title}\" removed successfully"
        _event.emit(AllNotesEvent.ShowMessage(msg))
    }

    companion object {
        private const val TAG = "AllNotesViewModel"
    }
}
