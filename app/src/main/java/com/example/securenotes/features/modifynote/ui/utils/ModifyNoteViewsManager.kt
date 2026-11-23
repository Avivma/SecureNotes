package com.example.securenotes.features.modifynote.ui.utils

import com.example.securenotes.features.modifynote.ui.editor.model.EditorSnapshot
import androidx.annotation.MainThread
import androidx.lifecycle.LiveData
import androidx.lifecycle.MediatorLiveData
import androidx.lifecycle.MutableLiveData
import com.example.securenotes.features.modifynote.domain.model.ModifyNoteModel
import com.example.securenotes.features.modifynote.ui.utils.ModifyNoteViewsManager.ViewFocus.ContentFocused
import com.example.securenotes.features.modifynote.ui.utils.ModifyNoteViewsManager.ViewFocus.TitleFocused
import com.example.securenotes.shared.ui.UndoableField
import com.example.securenotes.shared.utils.formatHumanFriendlyShort

@MainThread
class ModifyNoteViewsManager(
    titleOrigin: String = "",
    contentOrigin: EditorSnapshot = EditorSnapshot.EMPTY,
) {
    val title = UndoableField(titleOrigin)
    val content = UndoableField(contentOrigin)
    private val isSaveEnabled: MediatorLiveData<Boolean> = MediatorLiveData(false)
    private val canRedo: MediatorLiveData<Boolean> = MediatorLiveData(false)
    private val canUndo: MediatorLiveData<Boolean> = MediatorLiveData(false)
    private val modified: MutableLiveData<String> = MutableLiveData()
    private val created: MutableLiveData<String> = MutableLiveData()
    private var focusView: ViewFocus? = null

    private var modifiedTimestamp: Long = 0L
    var createdTimestamp: Long = 0L
        private set

    data class ViewData(
        val title: LiveData<String>,
        val content: LiveData<EditorSnapshot>,
        val isSaveEnabled: LiveData<Boolean>,
        val canRedo: LiveData<Boolean>,
        val canUndo: LiveData<Boolean>,
        val modified: LiveData<String>,
        val created: LiveData<String>,
        var isSearchBarVisible: Boolean = false,
        var searchActive: Boolean = false
    )

    fun getData(): ViewData {
        return ViewData(
            title = title.current,
            content = content.current,
            isSaveEnabled = isSaveEnabled,
            canRedo = canRedo,
            canUndo = canUndo,
            modified = modified,
            created = created
        )
    }

    init {
        isSaveEnabled.apply {
            addSource(title.hasChanged) { checkChanges() }
            addSource(content.hasChanged) { checkChanges() }
        }

        canRedo.apply {
            addSource(title.canRedo) { updateCanRedo(focusView) }
            addSource(content.canRedo) { updateCanRedo(focusView) }
        }
        canUndo.apply {
            addSource(title.canUndo) { updateCanUndo(focusView) }
            addSource(content.canUndo) { updateCanUndo(focusView) }
        }
        modified.value = modifiedTimestamp.formatHumanFriendlyShort()
        created.value = createdTimestamp.formatHumanFriendlyShort()
    }

    private fun checkChanges() {
        isSaveEnabled.value = title.hasChanged.value == true || content.hasChanged.value == true
    }

    private fun updateCanRedo(focusView: ViewFocus?) {
        when (focusView) {
            TitleFocused -> canRedo.value = title.canRedo.value == true
            ContentFocused -> canRedo.value = content.canRedo.value == true
            null -> {}
        }
    }

    private fun updateCanUndo(focusView: ViewFocus?) {
        when (focusView) {
            TitleFocused -> canUndo.value = title.canUndo.value == true
            ContentFocused -> canUndo.value = content.canUndo.value == true
            null -> {}
        }
    }

    fun isContentFocused(): Boolean = focusView is ContentFocused

    /**
     * Stamp the cursor position onto the current content snapshot in place.
     * Used by the formatting controller at the start of each typing burst so
     * that undoing all the way back restores the cursor to where the user
     * actually started typing — not to (0,0).
     *
     * Because [EditorSnapshot.equals] ignores cursor, this neither enables
     * the save button nor pushes a new undo entry.
     */
    fun anchorContentCursor(cursor: Int) {
        val current = content.current.value ?: return
        if (current.cursorStart == cursor && current.cursorEnd == cursor) return
        content.replaceCurrentInPlace(
            current.copy(cursorStart = cursor, cursorEnd = cursor)
        )
    }

    fun gotFocus(focusView: ViewFocus) {
        this.focusView = focusView
        updateCanRedo(focusView)
        updateCanUndo(focusView)
    }

    fun undo() {
        when (focusView) {
            TitleFocused -> title.undo()
            ContentFocused -> content.undo()
            null -> {}
        }
    }

    fun redo() {
        when (focusView) {
            TitleFocused -> title.redo()
            ContentFocused -> content.redo()
            null -> {}
        }
    }

    fun set(titleOrigin: String, contentOrigin: EditorSnapshot, updatedAt: Long, createdAt: Long) {
        modifiedTimestamp = updatedAt
        createdTimestamp = createdAt
        title.set(titleOrigin)
        content.set(contentOrigin)
        modified.value = modifiedTimestamp.formatHumanFriendlyShort()
        created.value = createdTimestamp.formatHumanFriendlyShort()
    }

    fun updateOrigin() {
        title.updateOrigin()
        content.updateOrigin()
    }

    fun updateModified(note: ModifyNoteModel) {
        modifiedTimestamp = note.updatedAt
        modified.value = modifiedTimestamp.formatHumanFriendlyShort()
    }

    sealed class ViewFocus {
        object TitleFocused : ViewFocus()
        object ContentFocused : ViewFocus()
    }
}
