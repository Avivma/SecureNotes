package com.example.securenotes.features.modifynote.ui.editor.model

import com.example.securenotes.shared.data.richtext.SpanData

/**
 * UI-layer snapshot of the content editor: the plain text, the list of formatting
 * spans (character offsets into [text]), and the current selection range.
 *
 * This is the unit pushed into the content [com.example.securenotes.shared.ui.UndoableField]
 * and applied back to the EditText on undo/redo. Stored as a `data class` so the
 * undo stack can dedupe via equality.
 */
data class EditorSnapshot(
    val text: String = "",
    val spans: List<SpanData> = emptyList(),
    val cursorStart: Int = 0,
    val cursorEnd: Int = 0,
) {
    /**
     * Equality compares only [text] and [spans]. The cursor is restoration
     * metadata, not content — two snapshots that differ only in cursor are
     * "the same" for the purposes of:
     *
     *  - `UndoableField.update()` — no new undo entry on cursor-only changes
     *  - `hasChanged` (the save-enable signal) — pure cursor moves don't
     *    enable save, and typing-then-reverting back to origin disables save
     *    even though the cursor has moved
     *  - The in-place cursor anchor path (see [com.example.securenotes.shared.ui.UndoableField.replaceCurrentInPlace])
     *    which writes a metadata-only change without polluting hasChanged
     */
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is EditorSnapshot) return false
        return text == other.text && spans == other.spans
    }

    override fun hashCode(): Int = 31 * text.hashCode() + spans.hashCode()

    companion object {
        val EMPTY = EditorSnapshot()
    }
}
