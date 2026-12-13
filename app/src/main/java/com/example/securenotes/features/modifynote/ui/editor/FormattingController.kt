package com.example.securenotes.features.modifynote.ui.editor

import android.text.Editable
import android.text.Spanned
import android.text.TextWatcher
import com.example.securenotes.features.modifynote.ui.editor.direction.LineDirection
import com.example.securenotes.features.modifynote.ui.editor.fold.FoldEdits
import com.example.securenotes.features.modifynote.ui.editor.fold.FoldLines
import com.example.securenotes.features.modifynote.ui.editor.format.HeadingFormatter
import com.example.securenotes.features.modifynote.ui.editor.format.InlineFormatter
import com.example.securenotes.features.modifynote.ui.editor.format.ListFormatter
import com.example.securenotes.features.modifynote.ui.editor.format.TypingStyle
import com.example.securenotes.features.modifynote.ui.editor.marker.MarkerRenderer
import com.example.securenotes.features.modifynote.ui.editor.model.CharFormat
import com.example.securenotes.features.modifynote.ui.editor.model.EditorSnapshot
import com.example.securenotes.features.modifynote.ui.editor.model.FormatAction
import com.example.securenotes.features.modifynote.ui.editor.model.FormattingActiveState
import com.example.securenotes.features.modifynote.ui.editor.model.InlineStyle
import com.example.securenotes.features.modifynote.ui.editor.recording.RecordingLineEdits
import com.example.securenotes.features.modifynote.ui.editor.recording.RecordingLines
import com.example.securenotes.features.modifynote.ui.editor.span.SpanCodec
import com.example.securenotes.features.modifynote.ui.editor.span.TextChange
import com.example.securenotes.shared.data.richtext.FoldToken
import com.example.securenotes.shared.data.richtext.RecordingToken

/**
 * Connects the content [FormatAwareEditText] to the rest of the screen.
 *
 * - **Edits → snapshots.** Every user edit is pushed to [onSnapshotCaptured] as an
 *   [EditorSnapshot]; the ViewModel keeps them for undo/redo and save.
 * - **Snapshots → editor.** [applySnapshot] shows a snapshot (initial load, undo, redo).
 * - **Formatting.** [perform] runs a [FormatAction]. Inline actions act on the
 *   selection, or with only a caret, set the style for the next typing ([TypingStyle]).
 * - **Toolbar state.** [onActiveStateChanged] receives what is active at the caret.
 * - **Recordings in the text.** A recording is a line of its own ([RecordingLines]
 *   keeps room for its item). An edit that would take one out is not made; [onRecordingRemovalRequested]
 *   is told instead, and makes it by calling `proceed` once the user agreed.
 *
 * - **Folded parts.** A fold is a header line, its lines and an end line ([FoldLines] hides what
 *   is not shown). An edit may not break a fold: one that would is not made. A backspace right
 *   after a closed fold marks it first; the next one deletes it whole.
 *
 * The formatting rules themselves live in `format/` and only touch the [Editable];
 * this class owns the [android.widget.EditText] and the order of operations.
 */
class FormattingController(
    private val editText: FormatAwareEditText,
    private val onSnapshotCaptured: (snapshot: EditorSnapshot, burstStartCursor: Int) -> Unit,
    private val onActiveStateChanged: (FormattingActiveState) -> Unit,
    private val onRecordingRemovalRequested: (uuids: Set<String>, proceed: () -> Unit) -> Unit =
        { _, proceed -> proceed() },
) {
    private val typingStyle = TypingStyle()
    private val recordingLines = RecordingLines(editText)
    private val foldLines = FoldLines(editText)

    /** The closed fold a backspace stopped at, by its place among the folds: one more backspace deletes it. */
    private var markedFold: Int? = null

    /** Where the caret stood when the fold was marked. */
    private var markedCaret = NO_CURSOR

    /** True while the caret is being moved off a line it may not stand on. */
    private var isMovingCaret = false

    /** The content before the running edit, kept only when it holds recordings. */
    private var beforeEdit: EditorSnapshot? = null

    /** Where the caret last stood, to know which way it moves onto a recording line. */
    private var lastCaret = 0

    /** True while this class changes the text itself, so the watcher ignores it. */
    private var isProgrammaticEdit = false

    /** True from beforeTextChanged to the end of afterTextChanged of a user edit. */
    private var isUserEditInProgress = false

    /** The text an edit is about to replace, and how each of its characters looked. */
    private var replacedText: CharSequence = ""
    private var replacedFormats: List<CharFormat> = emptyList()
    private var pendingChange: TextChange? = null

    /**
     * Cursor position when the current typing burst started, handed to the
     * ViewModel so undoing back past the burst puts the cursor where typing began.
     */
    private var burstStartCursor = NO_CURSOR

    private val watcher = object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {
            if (isProgrammaticEdit || s == null) return
            isUserEditInProgress = true
            if (burstStartCursor == NO_CURSOR) burstStartCursor = editText.selectionStart.coerceAtLeast(0)
            replacedText = s.subSequence(start, start + count).toString()
            beforeEdit = if (s.indexOf(RecordingToken.OPEN) >= 0) captureSnapshot() else null
            replacedFormats = (s as? Spanned)?.let { InlineFormatter.formatsOf(it, start, start + count) }.orEmpty()
        }

        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
            if (isProgrammaticEdit || s == null) return
            pendingChange = TextChange.of(replacedText, s, start, count)
        }

        override fun afterTextChanged(s: Editable?) {
            if (isProgrammaticEdit || s == null) return
            try {
                onUserEdit(s)
            } finally {
                isUserEditInProgress = false
            }
        }
    }

    private val selectionListener: (Int, Int) -> Unit = { start, end ->
        // Selection moves that are part of an edit are handled by the edit itself.
        // A caret put on a recording line moves on, and reports again from there.
        if (!isProgrammaticEdit && !isUserEditInProgress && !keepCaretOffRecordingLines()) {
            lastCaret = start
            // The keyboard may report the caret again where it already is; only a real move unmarks.
            if (start != markedCaret || end != markedCaret) unmarkFold()
            if (start != end || start != typingStyle.caret) typingStyle.reset()
            notifyActiveState()
        }
    }

    fun attach() {
        editText.addTextChangedListener(watcher)
        editText.onSelectionChangedListener = selectionListener
    }

    fun detach() {
        editText.removeTextChangedListener(watcher)
        editText.onSelectionChangedListener = null
    }

    // ── Snapshots ───────────────────────────────────────────────────────

    fun captureSnapshot(): EditorSnapshot {
        val text = editText.text
        return EditorSnapshot(
            text = text?.toString().orEmpty(),
            spans = text?.let(SpanCodec::extract).orEmpty(),
            cursorStart = editText.selectionStart.coerceAtLeast(0),
            cursorEnd = editText.selectionEnd.coerceAtLeast(0),
        )
    }

    /**
     * Shows [snapshot] in the editor. Does nothing when the editor already holds
     * the same content, which is the normal case while typing (the ViewModel
     * echoes every snapshot back), so the cursor is not disturbed.
     */
    fun applySnapshot(snapshot: EditorSnapshot) {
        val current = editText.text
        if (current?.toString() == snapshot.text && current?.let(SpanCodec::extract) == snapshot.spans) return

        isProgrammaticEdit = true
        try {
            if (current?.toString() != snapshot.text) editText.setText(snapshot.text)
            val text = editText.text ?: return
            SpanCodec.clear(text)
            SpanCodec.apply(text, snapshot.spans)
            rerender(text)
            editText.setSelection(
                snapshot.cursorStart.coerceIn(0, text.length),
                snapshot.cursorEnd.coerceIn(0, text.length),
            )
        } finally {
            isProgrammaticEdit = false
        }
        typingStyle.reset()
        notifyActiveState()
    }

    // ── Formatting ──────────────────────────────────────────────────────

    fun perform(action: FormatAction) {
        val text = editText.text ?: return
        if (action is FormatAction.InsertRecording) {
            insertRecording(text, action.uuid)
            return
        }
        val selection = currentSelection() ?: return
        val caret = selection.start

        when (action) {
            is FormatAction.ToggleInline ->
                if (selection.isCaret) {
                    typingStyle.toggle(action.style, formatBefore(text, caret), caret)
                } else {
                    edit(text) { InlineFormatter.toggle(text, selection.start, selection.end, action.style) }
                }

            is FormatAction.SetColor ->
                if (selection.isCaret) {
                    typingStyle.setColor(action.argb, formatBefore(text, caret), caret)
                } else {
                    edit(text) { InlineFormatter.setColor(text, selection.start, selection.end, action.argb) }
                }

            FormatAction.ClearFormatting ->
                if (selection.isCaret) {
                    typingStyle.clearStyles(formatBefore(text, caret), caret)
                } else {
                    edit(text) { InlineFormatter.clear(text, selection.start, selection.end) }
                }

            is FormatAction.SetHeading ->
                edit(text) { HeadingFormatter.set(text, selection.start, selection.end, action.level) }

            is FormatAction.ToggleList ->
                edit(text) { ListFormatter.toggle(text, selection.start, selection.end, action.type) }

            is FormatAction.InsertRecording -> Unit // handled above
        }
        notifyActiveState()
    }

    // ── Recordings in the text ──────────────────────────────────────────

    /**
     * The item of this recording is [heightPx] tall (with the room around it):
     * its line gets that height. Not an edit: nothing to undo.
     */
    fun setRecordingLineHeight(uuid: String, heightPx: Int) {
        if (!recordingLines.setHeight(uuid, heightPx)) return
        val text = editText.text ?: return
        runProgrammaticEdit(text) {}
        // The lines beneath moved, but the text box goes on drawing them from what it
        // drew before, at their old place (under the item). Setting the shadow, to the
        // nothing it already is, is the public call that makes it draw all its text anew.
        editText.setShadowLayer(0f, 0f, 0f, 0)
    }

    /** Takes the lines of these recordings out of the text (they were deleted elsewhere). One undo step. */
    fun removeRecordings(uuids: Set<String>) {
        val text = editText.text ?: return
        if (RecordingToken.uuidsIn(text).none { it in uuids }) return
        edit(text) { RecordingLineEdits.remove(text, uuids) }
        keepCaretOffRecordingLines()
        notifyActiveState()
    }

    /** One undo step. Works without a caret too: the recording then goes to the end. */
    private fun insertRecording(text: Editable, uuid: String) {
        val caret = currentSelection()?.start ?: text.length
        edit(text) {
            val newCaret = RecordingLineEdits.insert(text, caret, uuid)
            editText.setSelection(newCaret.coerceIn(0, text.length))
        }
        lastCaret = editText.selectionStart.coerceAtLeast(0)
        notifyActiveState()
    }

    /**
     * If the edit that was just made takes recordings out of the text, undoes
     * it and asks instead. Returns `true` when it did; the edit is then made,
     * widened to the recordings' whole lines, only when the answer is yes.
     */
    private fun askBeforeRemovingRecordings(text: Editable, change: TextChange): Boolean {
        val before = beforeEdit ?: return false
        val removal = RecordingLineEdits.removalBy(
            before = before.text,
            start = change.insertedStart,
            removedLength = change.replacedLength - change.keptPrefix - change.keptSuffix,
            inserted = text.subSequence(change.insertedStart, change.insertedEnd),
        ) ?: return false

        runProgrammaticEdit(text) {
            text.replace(change.start, change.start + change.newLength, replacedText)
            SpanCodec.clear(text)
            SpanCodec.apply(text, before.spans)
            editText.setSelection(
                before.cursorStart.coerceIn(0, text.length),
                before.cursorEnd.coerceIn(0, text.length),
            )
        }
        val proceed = { remove(removal, expectedText = before.text) }
        val textAfter = before.text.replaceRange(removal.start, removal.end, removal.replacement)
        // A recording shown twice in the text is still there after one of its lines went.
        val gone = removal.uuids - RecordingToken.uuidsIn(textAfter)
        if (gone.isEmpty()) proceed() else onRecordingRemovalRequested(gone, proceed)
        return true
    }

    private fun remove(removal: RecordingLineEdits.Removal, expectedText: String) {
        val text = editText.text ?: return
        edit(text) {
            if (text.toString() == expectedText) {
                text.replace(removal.start, removal.end, removal.replacement)
                editText.setSelection((removal.start + removal.replacement.length).coerceIn(0, text.length))
            } else {
                // The text changed while the question was open: the lines go, wherever they are now.
                RecordingLineEdits.remove(text, removal.uuids)
            }
            RecordingLineEdits.keepAlone(text)
        }
        keepCaretOffRecordingLines()
        lastCaret = editText.selectionStart.coerceAtLeast(0)
        notifyActiveState()
    }

    /** Moves a caret that stands on a recording line past it. Returns `true` if it moved. */
    private fun keepCaretOffRecordingLines(): Boolean {
        val text = editText.text ?: return false
        val caret = editText.selectionStart
        if (caret < 0 || caret != editText.selectionEnd || isMovingCaret) return false
        val target = RecordingLineEdits.caretOffLine(text, caret, cameFrom = lastCaret)
        if (target == caret) return false
        isMovingCaret = true
        try {
            editText.setSelection(target)
        } finally {
            isMovingCaret = false
        }
        return true
    }

    // ── Folded parts ────────────────────────────────────────────────────

    /** What the selection would fold, or why it cannot be folded. */
    sealed interface FoldCandidate {
        /** `[start, end)` of the text, and a short line to start from. */
        data class Ready(val start: Int, val end: Int, val text: String, val firstWords: String) : FoldCandidate
        data class Refused(val reason: FoldEdits.Refusal) : FoldCandidate
    }

    fun foldCandidate(): FoldCandidate {
        val text = editText.text
        val selection = currentSelection()
        if (text == null || selection == null) return FoldCandidate.Refused(FoldEdits.Refusal.NOTHING_SELECTED)
        FoldEdits.refusalFor(text, selection.start, selection.end)?.let { return FoldCandidate.Refused(it) }
        val range = FoldEdits.rangeToFold(text, selection.start, selection.end)
            ?: return FoldCandidate.Refused(FoldEdits.Refusal.NOTHING_SELECTED)
        val selected = text.subSequence(range.first, range.last + 1).toString()
        return FoldCandidate.Ready(range.first, range.last + 1, selected, FoldToken.firstWords(selected))
    }

    /** Folds `[start, end)`, as [foldCandidate] gave it, under [title]. One undo step. */
    fun fold(start: Int, end: Int, title: String) {
        val text = editText.text ?: return
        if (end > text.length || FoldEdits.refusalFor(text, start, end) != null) return
        edit(text) {
            val caret = FoldEdits.fold(text, start, end, title)
            editText.setSelection(caret.coerceIn(0, text.length))
        }
        afterFoldEdit()
    }

    /** Opens a closed fold, closes an open one. */
    fun toggleFold(index: Int) = changeFold(index) { text, fold -> FoldEdits.setHeader(text, fold, isOpen = !fold.isOpen) }

    fun renameFold(index: Int, title: String) = changeFold(index) { text, fold -> FoldEdits.setHeader(text, fold, title = title) }

    /** The fold's lines become ordinary text again. */
    fun unfold(index: Int) = changeFold(index) { text, fold -> FoldEdits.unfold(text, fold) }

    /** Takes the fold out with its text. The undo button brings it back. */
    fun deleteFold(index: Int) = changeFold(index) { text, fold ->
        editText.setSelection(FoldEdits.delete(text, fold).coerceIn(0, text.length))
    }

    /** Closes every open fold. One undo step. */
    fun foldAll() {
        val text = editText.text ?: return
        if (FoldToken.findAll(text).none { it.isOpen }) return
        edit(text) {
            FoldToken.findAll(text).asReversed().filter { it.isOpen }.forEach { FoldEdits.setHeader(text, it, isOpen = false) }
        }
        afterFoldEdit()
    }

    /** Opens the closed folds that hold [query], so a search can show what it found in them. */
    fun openFoldsContaining(query: String) {
        val text = editText.text ?: return
        if (query.isBlank()) return
        fun holdsIt(fold: FoldToken.Fold) =
            !fold.isOpen && text.subSequence(fold.bodyStart, fold.bodyEnd).contains(query, ignoreCase = true)
        if (FoldToken.findAll(text).none(::holdsIt)) return
        edit(text) {
            FoldToken.findAll(text).asReversed().filter(::holdsIt).forEach { FoldEdits.setHeader(text, it, isOpen = true) }
        }
        afterFoldEdit()
    }

    /** Opens the closed fold that hides the character at [offset] of the text, if one does. */
    fun openFoldAt(offset: Int) {
        val text = editText.text ?: return
        FoldEdits.closedFoldHiding(text, offset)?.let(::toggleFold)
    }

    /** The text inside the fold, as plain text (for a suggested short line). */
    fun foldText(index: Int): String {
        val text = editText.text ?: return ""
        val fold = FoldToken.findAll(text).getOrNull(index) ?: return ""
        return RecordingToken.toPlain(text.subSequence(fold.bodyStart, fold.bodyEnd).toString())
    }

    /** The item over this short line is [heightPx] tall (with the room around it). Not an edit. */
    fun setFoldLineHeight(title: String, heightPx: Int) {
        if (!foldLines.setHeight(title, heightPx)) return
        val text = editText.text ?: return
        runProgrammaticEdit(text) {}
        editText.setShadowLayer(0f, 0f, 0f, 0)
    }

    private fun changeFold(index: Int, change: (Editable, FoldToken.Fold) -> Unit) {
        val text = editText.text ?: return
        val fold = FoldToken.findAll(text).getOrNull(index) ?: return
        markedFold = null
        edit(text) {
            change(text, fold)
            FoldEdits.keepAlone(text)
        }
        afterFoldEdit()
    }

    private fun afterFoldEdit() {
        keepCaretOffRecordingLines()
        lastCaret = editText.selectionStart.coerceAtLeast(0)
        editText.setShadowLayer(0f, 0f, 0f, 0)
        notifyActiveState()
    }

    private fun unmarkFold() {
        if (markedFold == null) return
        markedFold = null
        editText.text?.let { runProgrammaticEdit(it) {} }
    }

    /**
     * If the edit that was just made breaks a fold, undoes it and returns
     * `true`. An edit breaks a fold when it leaves a token without its partner,
     * or takes a part out of a closed fold, whose text is not shown. The usual
     * such edit is a backspace right after a closed fold: the first one marks
     * the fold, the second deletes it whole.
     */
    private fun keepFoldsWhole(text: Editable, change: TextChange): Boolean {
        val before = beforeEdit ?: return false
        if (!FoldToken.hasAny(before.text)) return false
        val removedLength = change.replacedLength - change.keptPrefix - change.keptSuffix
        val broken = FoldEdits.closedFoldBrokenBy(before.text, change.insertedStart, removedLength)
        val leavesTokensUnpaired = FoldToken.isWellFormed(before.text) && !FoldToken.isWellFormed(text)
        if (broken == null && !leavesTokensUnpaired) return false

        val wasMarked = markedFold
        markedFold = if (broken != null && broken != wasMarked) broken else null
        runProgrammaticEdit(text) {
            text.replace(change.start, change.start + change.newLength, replacedText)
            SpanCodec.clear(text)
            SpanCodec.apply(text, before.spans)
            editText.setSelection(
                before.cursorStart.coerceIn(0, text.length),
                before.cursorEnd.coerceIn(0, text.length),
            )
        }
        burstStartCursor = NO_CURSOR
        markedCaret = editText.selectionStart
        if (broken != null && broken == wasMarked) deleteFold(broken)
        return true
    }

    private fun rerender(text: Editable) {
        MarkerRenderer.rerender(text)
        val hidden = foldLines.render(text, markedFold)
        recordingLines.render(text, hidden)
    }

    fun queryActiveState(): FormattingActiveState {
        val text = editText.text ?: return FormattingActiveState()
        val hasFolds = FoldToken.hasAny(text)
        val selection = currentSelection() ?: return FormattingActiveState(hasFolds = hasFolds)
        val caret = selection.start

        val format = if (selection.isCaret) {
            typingStyle.resolve(formatBefore(text, caret))
        } else {
            CharFormat(
                styles = InlineStyle.entries
                    .filter { InlineFormatter.isActive(text, selection.start, selection.end, it) }
                    .toSet(),
                color = InlineFormatter.colorAt(text, selection.start, selection.end),
            )
        }
        return FormattingActiveState(
            inlineStyles = format.styles,
            color = format.color,
            heading = HeadingFormatter.levelAt(text, caret),
            list = ListFormatter.typeAt(text, caret),
            hasSelection = !selection.isCaret,
            hasFolds = hasFolds,
        )
    }

    // ── Internals ───────────────────────────────────────────────────────

    /**
     * Sets the formatting of the edited region explicitly instead of trusting how
     * Android moved the span edges. When a keyboard rewrites the whole word being
     * typed, Android stretches the spans around it over the new word, which made
     * earlier letters take the color or style of their neighbours.
     */
    private fun onUserEdit(text: Editable) {
        val change = pendingChange
        pendingChange = null
        if (change != null && askBeforeRemovingRecordings(text, change)) return
        if (change != null && keepFoldsWhole(text, change)) return
        markedFold = null
        if (change != null) {
            runProgrammaticEdit(text) {
                keepFormattingOfUnchangedLetters(text, change)
                if (change.hasInsertion) {
                    formatTypedLetters(text, change)
                    if (change.isSingleCharInsertion) handleTypedCharacter(text, change.insertedStart)
                } else {
                    val caret = LineDirection.onDeleted(text, replacedText, change.start)
                        ?: LineDirection.keepWhenLettersErased(text, replacedText, change.start)
                    caret?.let(editText::setSelection)
                }
                LineDirection.removeFromWrittenLines(text, change.start, change.start + change.newLength)
                RecordingLineEdits.keepAlone(text)
                FoldEdits.keepAlone(text)
            }
        }
        keepCaretOffRecordingLines()
        lastCaret = editText.selectionStart.coerceAtLeast(0)
        followCaretWithTypingStyle()
        pushSnapshot()
        notifyActiveState()
    }

    /** Letters the keyboard rewrote without changing keep exactly the format they had. */
    private fun keepFormattingOfUnchangedLetters(text: Editable, change: TextChange) {
        InlineFormatter.applyFormats(text, change.start, replacedFormats.take(change.keptPrefix))
        InlineFormatter.applyFormats(text, change.insertedEnd, replacedFormats.takeLast(change.keptSuffix))
    }

    /** Typed letters continue the letter before them, adjusted by any style picked for typing. */
    private fun formatTypedLetters(text: Editable, change: TextChange) {
        val format = typingStyle.resolve(formatBefore(text, change.insertedStart))
        InlineFormatter.applyFormat(text, change.insertedStart, change.insertedEnd, format)
    }

    /** Shortcuts triggered by a single typed character. */
    private fun handleTypedCharacter(text: Editable, position: Int) {
        when (text[position]) {
            '\n' -> onNewline(text, position)
            ' ' -> HeadingFormatter.applyShortcut(text, position)
        }
    }

    /** Enter continues a list, and keeps the new line in the direction of the line above. */
    private fun onNewline(text: Editable, position: Int) {
        val listCaret = ListFormatter.onNewline(text, position)
        val directionCaret = LineDirection.continueFromLineAbove(text, listCaret ?: (position + 1))
        (directionCaret ?: listCaret)?.let(editText::setSelection)
    }

    /** A formatting change made from the toolbar: one undo step. */
    private fun edit(text: Editable, change: () -> Unit) {
        runProgrammaticEdit(text, change)
        followCaretWithTypingStyle()
        pushSnapshot()
    }

    private inline fun runProgrammaticEdit(text: Editable, change: () -> Unit) {
        isProgrammaticEdit = true
        try {
            change()
            // List markers and recording lines may have been added or broken: redraw them.
            rerender(text)
        } finally {
            isProgrammaticEdit = false
        }
    }

    private fun followCaretWithTypingStyle() {
        val start = editText.selectionStart
        if (start >= 0 && start == editText.selectionEnd) typingStyle.follow(start)
    }

    private fun pushSnapshot() {
        val anchor = burstStartCursor
        burstStartCursor = NO_CURSOR
        onSnapshotCaptured(captureSnapshot(), anchor)
    }

    private fun notifyActiveState() = onActiveStateChanged(queryActiveState())

    /** What typing at [position] produces by default: the format of the character before it. */
    private fun formatBefore(text: Editable, position: Int): CharFormat =
        InlineFormatter.formatAt(text, position - 1)

    private fun currentSelection(): Selection? {
        val a = editText.selectionStart
        val b = editText.selectionEnd
        if (a < 0 || b < 0) return null
        return Selection(minOf(a, b), maxOf(a, b))
    }

    private data class Selection(val start: Int, val end: Int) {
        val isCaret: Boolean get() = start == end
    }

    private companion object {
        const val NO_CURSOR = -1
    }
}
