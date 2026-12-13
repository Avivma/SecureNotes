package com.example.securenotes.features.modifynote.ui.editor.fold

import android.text.Editable
import com.example.securenotes.features.modifynote.ui.editor.recording.RecordingLineEdits
import com.example.securenotes.features.modifynote.ui.editor.span.TextLines
import com.example.securenotes.shared.data.richtext.FoldToken

/**
 * The text operations behind a folded part of the note. Like a recording line,
 * each of a fold's two tokens stands alone on its line and leaves the text only
 * together with the other one.
 */
object FoldEdits {

    /** Why a selection cannot be folded. */
    enum class Refusal { NOTHING_SELECTED, TOUCHES_A_FOLD }

    /** The part of `[start, end)` that would be folded: the selection without the empty space around it. */
    fun rangeToFold(text: CharSequence, start: Int, end: Int): IntRange? {
        var from = start.coerceIn(0, text.length)
        var to = end.coerceIn(from, text.length)
        while (from < to && text[from].isWhitespace()) from++
        while (to > from && text[to - 1].isWhitespace()) to--
        return if (from < to) from until to else null
    }

    /** `null` when `[start, end)` can be folded. A fold cannot hold another fold, nor a part of one. */
    fun refusalFor(text: CharSequence, start: Int, end: Int): Refusal? {
        val range = rangeToFold(text, start, end) ?: return Refusal.NOTHING_SELECTED
        val linesStart = TextLines.lineStart(text, range.first)
        val linesEnd = TextLines.lineContentEnd(text, range.last + 1)
        val isInsideAFold = FoldToken.findAll(text).any { range.first >= it.headerStart && range.first <= it.endEnd }
        return if (isInsideAFold || FoldToken.touchesToken(text, linesStart, linesEnd)) Refusal.TOUCHES_A_FOLD else null
    }

    /**
     * Folds `[start, end)` under [title], closed. Text of the same line before
     * and after the selection goes to lines of its own. Returns where the caret
     * goes: the start of the line after the fold.
     */
    fun fold(text: Editable, start: Int, end: Int, title: String): Int {
        // What is left of the line starts a line of its own: without the space that parted it from the selection.
        var restStart = end
        while (restStart < text.length && text[restStart] == ' ') restStart++
        val isRestOfLine = restStart < text.length && !text.startsWith("\n", restStart)
        if (isRestOfLine) text.delete(end, restStart)
        val isAtLineEnd = end == text.length || text[end] == '\n'
        text.insert(end, "\n" + FoldToken.END + if (isAtLineEnd) "" else "\n")

        val isAtLineStart = start == 0 || text[start - 1] == '\n'
        val header = FoldToken.header(title, isOpen = false)
        val head = (if (isAtLineStart) "" else "\n") + header + "\n"
        text.insert(start, head)

        val headerStart = start + if (isAtLineStart) 0 else 1
        val endStart = end + 1 + head.length
        RecordingLineEdits.keepFormattingOff(text, endStart, endStart + FoldToken.END.length)
        RecordingLineEdits.keepFormattingOff(text, headerStart, headerStart + header.length)
        keepAlone(text)
        val fold = FoldToken.findAll(text).firstOrNull { it.headerStart == headerStart }
        return ((fold?.endEnd ?: (endStart + FoldToken.END.length)) + 1).coerceAtMost(text.length)
    }

    /** Opens or closes the fold, or gives it another short line. */
    fun setHeader(text: Editable, fold: FoldToken.Fold, title: String = fold.title, isOpen: Boolean = fold.isOpen) {
        val header = FoldToken.header(title, isOpen)
        text.replace(fold.headerStart, fold.headerEnd, header)
        RecordingLineEdits.keepFormattingOff(text, fold.headerStart, fold.headerStart + header.length)
    }

    /** The lines of the fold become ordinary text again; its short line is dropped. */
    fun unfold(text: Editable, fold: FoldToken.Fold) {
        when {
            fold.endEnd < text.length && text[fold.endEnd] == '\n' -> text.delete(fold.endStart, fold.endEnd + 1)
            fold.endStart > 0 && text[fold.endStart - 1] == '\n' -> text.delete(fold.endStart - 1, fold.endEnd)
            else -> text.delete(fold.endStart, fold.endEnd)
        }
        val headerLineEnd = if (fold.headerEnd < text.length && text[fold.headerEnd] == '\n') fold.headerEnd + 1 else fold.headerEnd
        text.delete(fold.headerStart, headerLineEnd)
    }

    /** Takes the fold out with everything in it. Returns where the caret goes. */
    fun delete(text: Editable, fold: FoldToken.Fold): Int {
        var from = fold.headerStart
        var to = fold.endEnd
        if (to < text.length && text[to] == '\n') to++ else if (from > 0 && text[from - 1] == '\n') from--
        text.delete(from, to)
        return from.coerceAtMost(text.length)
    }

    /**
     * After an edit: every fold token stands alone on its line with a line
     * break after it, and an open fold has at least one line, so there is a
     * place for the caret inside it.
     */
    fun keepAlone(text: Editable) {
        for (range in FoldToken.tokenRanges(text).asReversed()) {
            val end = range.last + 1
            if (end == text.length || text[end] != '\n') text.insert(end, "\n")
            if (range.first > 0 && text[range.first - 1] != '\n') text.insert(range.first, "\n")
        }
        for (fold in FoldToken.findAll(text).asReversed()) {
            if (fold.endStart <= fold.headerEnd + 1) text.insert(fold.headerEnd, "\n")
        }
    }

    /** Which closed fold hides the character at [offset], as its place in the list of folds; `null` for none. */
    fun closedFoldHiding(text: CharSequence, offset: Int): Int? =
        FoldToken.findAll(text)
            .indexOfFirst { !it.isOpen && offset >= it.bodyStart && offset < it.endStart }
            .takeIf { it >= 0 }

    /**
     * Which closed fold an edit would break into, as its place in the list of
     * folds; `null` for none. [before] is the text before the edit, which took
     * [removedLength] characters out at [start]. Taking out a part of a closed
     * fold, or the line break after it (a backspace at the start of the line
     * beneath), counts; taking the whole fold out with the text around it does not.
     */
    fun closedFoldBrokenBy(before: String, start: Int, removedLength: Int): Int? {
        if (removedLength <= 0) return null
        val removedEnd = start + removedLength
        val index = FoldToken.findAll(before).indexOfFirst { fold ->
            val touches = start <= fold.endEnd && removedEnd > fold.headerStart
            val takesAll = start <= fold.headerStart && removedEnd >= fold.endEnd
            !fold.isOpen && touches && !takesAll
        }
        return index.takeIf { it >= 0 }
    }
}
