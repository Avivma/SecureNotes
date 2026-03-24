package com.example.securenotes.features.main.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.securenotes.core.di.IODispatcher
import com.example.securenotes.core.utils.L
import com.example.securenotes.features.main.domain.usecase.ObserveNotesUseCase
import com.example.securenotes.features.main.domain.usecase.ReorderNotesUseCase
import com.example.securenotes.features.main.ui.model.UiNote
import com.example.securenotes.features.main.ui.model.UiNoteConverter
import com.example.securenotes.features.main.ui.state.MainEvent
import com.example.securenotes.features.main.ui.state.MainIntention
import com.example.securenotes.features.main.ui.state.MainState
import com.example.securenotes.shared.removenote.domain.usecase.RemoveNoteUseCase
import com.example.securenotes.shared.utils.Consts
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
class MainViewModel @Inject constructor(
    @IODispatcher private val ioDispatcher: CoroutineDispatcher,
    private val observeNotesUseCase: ObserveNotesUseCase,
    private val removeNoteUseCase: RemoveNoteUseCase,
    private val reorderNotesUseCase: ReorderNotesUseCase
) : ViewModel() {

    private val _state = MutableStateFlow<MainState>(MainState.Loading)
    val state: StateFlow<MainState> = _state.asStateFlow()

    private val _event = MutableSharedFlow<MainEvent>(extraBufferCapacity = 1)
    val event: SharedFlow<MainEvent> = _event.asSharedFlow()

    init {
        viewModelScope.launch(ioDispatcher) {
            observeNotesUseCase()
                .map { notes -> notes.map(UiNoteConverter::fromDomain) }
                .collect { notes ->
                    L.i("$TAG - notes updated: ${notes.size}")
                    _state.value = MainState.DisplayNotes(notes)
                }
        }
    }

    fun action(intention: MainIntention) {
        viewModelScope.launch(ioDispatcher) {
            when (intention) {
                MainIntention.AddNote -> _event.emit(MainEvent.NavigateToModifyNote(Consts.NO_ID))
                is MainIntention.EditNote -> _event.emit(MainEvent.NavigateToModifyNote(intention.note.id))
                is MainIntention.RemoveNote -> removeNote(intention.note, intention.displayDialog)
                MainIntention.OpenSearch -> _event.emit(MainEvent.NavigateToSearch)
                is MainIntention.Reorder -> reorderNotesUseCase(intention.noteIds)
            }
        }
    }

    private suspend fun removeNote(note: UiNote, displayDialog: Boolean) {
        if (displayDialog) {
            _event.emit(MainEvent.ShowDeleteConfirmation(note))
            return
        }
        val noteRemoved = removeNoteUseCase(note.id)
        if (!noteRemoved) {
            L.e("$TAG - Failed to remove note with id: ${note.id}")
            _event.emit(MainEvent.ShowMessage("Failed to remove note"))
            return
        }
        val msg = if (note.title.isEmpty()) "Note removed" else "Note \"${note.title}\" removed successfully"
        _event.emit(MainEvent.ShowMessage(msg))
    }

    companion object {
        private const val TAG = "MainViewModel"
    }
}
