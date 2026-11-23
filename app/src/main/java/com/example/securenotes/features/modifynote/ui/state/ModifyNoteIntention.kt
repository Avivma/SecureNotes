package com.example.securenotes.features.modifynote.ui.state

import com.example.securenotes.features.modifynote.ui.editor.model.EditorSnapshot
import com.example.securenotes.features.modifynote.ui.utils.ModifyNoteViewsManager.ViewFocus

sealed class ModifyNoteIntention {
    data class Init(val noteId: Int, val searchText: String = "") : ModifyNoteIntention()
    data class GotFocus(val focusView: ViewFocus) : ModifyNoteIntention()
    data class TitleChanged(val text: String) : ModifyNoteIntention()
    data class ContentChanged(val snapshot: EditorSnapshot) : ModifyNoteIntention()
    object SaveNote : ModifyNoteIntention()
    object BackPressed : ModifyNoteIntention()
    object MinimizedPressed : ModifyNoteIntention()
    data class RemoveNote(val noteId: Int, val displayDialog: Boolean = false) : ModifyNoteIntention()
    object DismissDeleteDialog : ModifyNoteIntention()
    object Undo : ModifyNoteIntention()
    object UndoContinuously : ModifyNoteIntention()
    object UndoStop : ModifyNoteIntention()
    object Redo : ModifyNoteIntention()
    object RedoContinuously : ModifyNoteIntention()
    object RedoStop : ModifyNoteIntention()
    object OpenMenu : ModifyNoteIntention()
    object RevealSearch : ModifyNoteIntention()
    object HideSearch : ModifyNoteIntention()
    object ClearSearch : ModifyNoteIntention()
    data class SearchActiveChanged(val isActive: Boolean) : ModifyNoteIntention()
}
