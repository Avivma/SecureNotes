package com.example.securenotes.features.modifynote.ui.state

import com.example.securenotes.features.modifynote.ui.editor.model.EditorSnapshot

sealed class ModifyNoteEvent {
    data class ShowMessage(val message: String) : ModifyNoteEvent()
    object NavigateBack : ModifyNoteEvent()
    data class PerformSearch(val searchText: String) : ModifyNoteEvent()
    object ClearSearch : ModifyNoteEvent()
    object HideSearch : ModifyNoteEvent()
    object ShowMenu : ModifyNoteEvent()
    /** Pushes a content snapshot to the editor. Used for initial load + undo/redo only. */
    data class ApplyContentSnapshot(val snapshot: EditorSnapshot) : ModifyNoteEvent()
}
