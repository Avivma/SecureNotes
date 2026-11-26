package com.example.securenotes.features.modifynote.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.securenotes.core.di.IODispatcher
import com.example.securenotes.core.di.MainDispatcher
import com.example.securenotes.core.utils.L
import com.example.securenotes.features.modifynote.domain.model.ModifyNoteModel
import com.example.securenotes.features.modifynote.domain.usecase.GetNoteUseCase
import com.example.securenotes.features.modifynote.domain.usecase.SaveNoteUseCase
import com.example.securenotes.features.modifynote.ui.state.ModifyNoteEvent
import com.example.securenotes.features.modifynote.ui.state.ModifyNoteIntention
import com.example.securenotes.features.modifynote.ui.state.ModifyNoteUiState
import com.example.securenotes.features.modifynote.ui.utils.ContinuousButtonOperationManager
import com.example.securenotes.features.modifynote.ui.editor.model.EditorSnapshot
import com.example.securenotes.features.modifynote.ui.utils.ModifyNoteViewsManager
import com.example.securenotes.features.modifynote.ui.utils.ModifyNoteViewsManager.ViewData
import com.example.securenotes.features.modifynote.ui.utils.ModifyNoteViewsManager.ViewFocus
import com.example.securenotes.shared.data.richtext.MarkerMigration
import com.example.securenotes.shared.data.richtext.RichContent
import com.example.securenotes.shared.domain.usecase.RecordNoteOpenedUseCase
import com.example.securenotes.shared.removenote.domain.usecase.RemoveNoteUseCase
import com.example.securenotes.shared.utils.Consts
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class ModifyNoteViewModel @Inject constructor(
    @IODispatcher private val ioDispatcher: CoroutineDispatcher,
    @MainDispatcher private val mainDispatcher: CoroutineDispatcher,
    private val saveNoteUseCase: SaveNoteUseCase,
    private val removeNoteUseCase: RemoveNoteUseCase,
    private val getNoteUseCase: GetNoteUseCase,
    private val recordNoteOpenedUseCase: RecordNoteOpenedUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow(ModifyNoteUiState())
    val state: StateFlow<ModifyNoteUiState> = _state.asStateFlow()

    private val _event = MutableSharedFlow<ModifyNoteEvent>(extraBufferCapacity = 16)
    val event: SharedFlow<ModifyNoteEvent> = _event.asSharedFlow()

    private val viewsManager = ModifyNoteViewsManager()
    val data: ViewData = viewsManager.getData()

    private var justBeenDeleted = false
    private var isInitialized = false
    private var currentNoteId: Int = Consts.NO_ID

    private val continuousUndoManager = ContinuousButtonOperationManager(
        scope = viewModelScope,
        continuouslyAdditionCondition = data.canUndo
    )
    private val continuousRedoManager = ContinuousButtonOperationManager(
        scope = viewModelScope,
        continuouslyAdditionCondition = data.canRedo
    )

    fun action(intention: ModifyNoteIntention) {
        viewModelScope.launch(ioDispatcher) {
            when (intention) {
                is ModifyNoteIntention.Init -> init(intention.noteId, intention.searchText)
                is ModifyNoteIntention.GotFocus -> gotFocus(intention.focusView)
                is ModifyNoteIntention.TitleChanged -> titleChanged(intention.text)
                is ModifyNoteIntention.ContentChanged -> contentChanged(intention.snapshot)
                ModifyNoteIntention.SaveNote -> saveNote()
                ModifyNoteIntention.MinimizedPressed -> { if (hasChangedOccurred()) saveNote() }
                ModifyNoteIntention.BackPressed -> backPressed()
                is ModifyNoteIntention.RemoveNote -> removeNote(intention.displayDialog)
                ModifyNoteIntention.DismissDeleteDialog -> _state.update { it.copy(showDeleteDialog = false) }
                ModifyNoteIntention.Undo -> undo()
                ModifyNoteIntention.UndoContinuously -> undoContinuously()
                ModifyNoteIntention.UndoStop -> undoStop()
                ModifyNoteIntention.Redo -> redo()
                ModifyNoteIntention.RedoContinuously -> redoContinuously()
                ModifyNoteIntention.RedoStop -> redoStop()
                ModifyNoteIntention.OpenMenu -> _event.emit(ModifyNoteEvent.ShowMenu)
                ModifyNoteIntention.RevealSearch -> revealSearch()
                ModifyNoteIntention.HideSearch -> hideSearch()
                ModifyNoteIntention.ClearSearch -> _event.emit(ModifyNoteEvent.ClearSearch)
                is ModifyNoteIntention.SearchActiveChanged -> data.searchActive = intention.isActive
            }
        }
    }

    private suspend fun init(noteId: Int, searchText: String) {
        // The screen asks again each time it comes back (from the note's recordings); the
        // note is already loaded then, and may have got its id from a save meanwhile.
        if (isInitialized) return
        isInitialized = true
        setNoteId(noteId)
        if (isNoteIdValid(noteId)) recordNoteOpenedUseCase(noteId)
        fetchData(searchText)
    }

    private suspend fun titleChanged(text: String) {
        withContext(mainDispatcher) { viewsManager.title.update(text) }
    }

    /**
     * Called directly from the FormattingController's callback (runs on main
     * thread). Bypasses the async action dispatch so that `canUndo`,
     * `hasChanged`, and `isSaveEnabled` update instantly — not after a
     * coroutine round-trip.
     *
     * @param oldCursorAnchor If `>= 0`, the previous current snapshot's cursor
     * is updated to this position before the new snapshot is pushed. The
     * controller passes the cursor position captured in `beforeTextChanged`
     * at the start of a typing burst, so undoing all the way back restores
     * the cursor where the user actually started typing.
     */
    @androidx.annotation.MainThread
    fun updateContentNow(snapshot: EditorSnapshot, oldCursorAnchor: Int = -1) {
        if (oldCursorAnchor >= 0) {
            viewsManager.anchorContentCursor(oldCursorAnchor)
        }
        viewsManager.content.update(snapshot)
    }

    private suspend fun contentChanged(snapshot: EditorSnapshot) {
        withContext(mainDispatcher) { viewsManager.content.update(snapshot) }
    }

    private suspend fun fetchData(searchText: String) {
        if (!isNoteIdValid(currentNoteId)) return
        try {
            val note: ModifyNoteModel? = getNoteUseCase(currentNoteId)
            if (note != null) {
                // Migrate legacy span-based Bold/Underline/Bullet/Ordered
                // to text-embedded markers (*...*,  _..._, "- ", "N. ")
                val migrated = MarkerMigration.migrate(note.content)
                val initialSnapshot = EditorSnapshot(
                    text = migrated.text,
                    spans = migrated.spans,
                )
                setData(note.title, initialSnapshot, note.updatedAt, note.createdAt)
                _event.emit(ModifyNoteEvent.ApplyContentSnapshot(initialSnapshot))
                if (searchText.isNotEmpty()) {
                    delay(150) // avoid race-condition with search bar
                    _state.update { it.copy(isSearchBarVisible = true) }
                    _event.emit(ModifyNoteEvent.PerformSearch(searchText))
                }
            } else {
                _event.emit(ModifyNoteEvent.ShowMessage("Note not found"))
            }
        } catch (e: Exception) {
            _event.emit(ModifyNoteEvent.ShowMessage("Failed to load note"))
        }
    }

    private suspend fun gotFocus(focusView: ViewFocus) {
        withContext(mainDispatcher) { viewsManager.gotFocus(focusView) }
    }

    /**
     * The id of the note, saving it first if it is a new note that was never
     * saved. A voice recording can only hang on a saved note.
     * Returns [Consts.NO_ID] if saving failed.
     */
    suspend fun ensureNoteSaved(): Int = withContext(ioDispatcher) {
        if (!isNoteIdValid(currentNoteId)) saveNote(showSuccessMessage = false)
        currentNoteId
    }

    private fun setNoteId(noteId: Int) {
        currentNoteId = noteId
        _state.update { it.copy(noteId = noteId) }
    }

    private suspend fun saveNote(showSuccessMessage: Boolean = true) {
        val note = getModelWithCurrentData()
        if (justBeenDeleted) {
            L.i("$TAG - saveNote - note just deleted, skip. note = $note")
            return
        }
        try {
            val resultedNoteId = saveNoteUseCase(note)
            if (isNoteIdValid(resultedNoteId)) {
                L.i("$TAG - saveNote - saved note = $note")
                setNoteId(resultedNoteId)
                updateData(note)
                if (showSuccessMessage) _event.emit(ModifyNoteEvent.ShowMessage("Note saved successfully"))
            } else {
                L.i("$TAG - Error saving note. Latest noteId = $currentNoteId")
                _event.emit(ModifyNoteEvent.ShowMessage("Failed to save note"))
            }
        } catch (e: Exception) {
            L.e("$TAG - Error saving note: ${e.message}")
            _event.emit(ModifyNoteEvent.ShowMessage("Failed to save note"))
        }
    }

    private suspend fun backPressed() {
        if (hasChangedOccurred()) saveNote()
        _event.emit(ModifyNoteEvent.NavigateBack)
    }

    private suspend fun removeNote(displayDialog: Boolean) {
        // A new note may have been saved since the screen opened, so its current id counts.
        if (!isNoteIdValid(currentNoteId)) {
            justBeenDeleted = true
            _event.emit(ModifyNoteEvent.NavigateBack)
            return
        }
        val note = getModelWithCurrentData()
        if (displayDialog) {
            _state.update { it.copy(showDeleteDialog = true) }
            return
        }
        val noteRemoved = removeNoteUseCase(note.id)
        if (!noteRemoved) {
            L.e("$TAG - Failed to remove note with id: ${note.id}")
            _event.emit(ModifyNoteEvent.ShowMessage("Failed to remove note"))
            return
        }
        justBeenDeleted = true
        _state.update { it.copy(showDeleteDialog = false) }
        val msg = if (note.title.isEmpty()) "Note removed" else "Note \"${note.title}\" removed successfully"
        _event.emit(ModifyNoteEvent.ShowMessage(msg))
        _event.emit(ModifyNoteEvent.NavigateBack)
    }

    private suspend fun undo() {
        withContext(mainDispatcher) { viewsManager.undo() }
        emitContentSnapshotIfFocused()
    }

    private suspend fun redo() {
        withContext(mainDispatcher) { viewsManager.redo() }
        emitContentSnapshotIfFocused()
    }

    private fun undoContinuously() {
        continuousUndoManager.start {
            viewsManager.undo()
            if (viewsManager.isContentFocused()) {
                val snapshot = data.content.value ?: EditorSnapshot.EMPTY
                _event.tryEmit(ModifyNoteEvent.ApplyContentSnapshot(snapshot))
            }
        }
    }

    private fun undoStop() {
        continuousUndoManager.stop()
    }

    private fun redoContinuously() {
        continuousRedoManager.start {
            viewsManager.redo()
            if (viewsManager.isContentFocused()) {
                val snapshot = data.content.value ?: EditorSnapshot.EMPTY
                _event.tryEmit(ModifyNoteEvent.ApplyContentSnapshot(snapshot))
            }
        }
    }

    private fun redoStop() {
        continuousRedoManager.stop()
    }

    private suspend fun emitContentSnapshotIfFocused() {
        if (withContext(mainDispatcher) { viewsManager.isContentFocused() }) {
            val snapshot = withContext(mainDispatcher) { data.content.value ?: EditorSnapshot.EMPTY }
            _event.emit(ModifyNoteEvent.ApplyContentSnapshot(snapshot))
        }
    }

    private suspend fun revealSearch() {
        _state.update { it.copy(isSearchBarVisible = true) }
    }

    private suspend fun hideSearch() {
        _state.update { it.copy(isSearchBarVisible = false) }
        data.searchActive = false
        _event.emit(ModifyNoteEvent.HideSearch)
    }

    private fun hasChangedOccurred(): Boolean = data.isSaveEnabled.value == true

    private fun isNoteIdValid(id: Int): Boolean = id != Consts.NO_ID

    private fun getModelWithCurrentData(): ModifyNoteModel {
        val snapshot = data.content.value ?: EditorSnapshot.EMPTY
        return ModifyNoteModel(
            id = currentNoteId,
            title = data.title.value.orEmpty(),
            content = RichContent(text = snapshot.text, spans = snapshot.spans),
            updatedAt = System.currentTimeMillis(),
            createdAt = viewsManager.createdTimestamp
        )
    }

    private suspend fun updateData(note: ModifyNoteModel) {
        withContext(mainDispatcher) {
            viewsManager.updateOrigin()
            viewsManager.updateModified(note)
        }
    }

    private suspend fun setData(title: String, content: EditorSnapshot, updatedAt: Long, createdAt: Long) {
        withContext(mainDispatcher) { viewsManager.set(title, content, updatedAt, createdAt) }
    }

    companion object {
        private const val TAG = "ModifyNoteViewModel"
    }
}
