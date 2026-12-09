package com.example.securenotes.features.modifynote.ui.editor.recording

import android.text.Editable
import android.text.Spanned
import com.example.securenotes.features.modifynote.ui.editor.direction.LineDirection
import com.example.securenotes.features.modifynote.ui.editor.fold.NoCaretSpan
import com.example.securenotes.features.modifynote.ui.editor.format.InlineFormatter
import com.example.securenotes.features.modifynote.ui.editor.span.TextLines
import com.example.securenotes.features.modifynote.ui.editor.span.hasParagraphFlag
import com.example.securenotes.shared.data.richtext.RecordingToken

/**
 * The text operations behind a recording placed in the note. A recording line
 * is one unit: it holds nothing but its token, a line break follows it, the
 * caret never stands on it, and it leaves the text only as a whole.
 */
internal object RecordingLineEdits {

    /**
     * An edit that would take recordings out of the text. Instead of the edit,
     * `[start, end)` of the text before it is replaced by [replacement]: what
     * the user removed, widened to the whole lines of the recordings it touched.
     */
    data class Removal(val uuids: Set<String>, val start: Int, val end: Int, val replacement: String)

    /**
     * Puts the recording [uuid] beneath the line the caret is on, or on that
     * line if it is empty. Returns where the caret goes: the start of the line
     * after the recording.
     */
    fun insert(text: Editable, caret: Int, uuid: String): Int {
        val token = RecordingToken.of(uuid)
        val line = TextLines.paragraphAt(text, caret.coerceIn(0, text.length))
        val at: Int
        when {
            LineDirection.isBlank(text, line.start, line.contentEnd) -> {
                at = line.start
                text.replace(line.start, line.contentEnd, token)
            }
            line.end > line.contentEnd -> {
                at = line.end
                text.insert(at, token)
            }
            else -> {
                at = text.length + 1
                text.append("\n").append(token)
            }
        }
        val end = at + token.length
        if (end == text.length || text[end] != '\n') text.insert(end, "\n")
        keepFormattingOff(text, at, end)
        return end + 1
    }

    /** A recording line (or a fold's token line) is neither a heading nor styled, whatever stood around the place it was put in. */
    fun keepFormattingOff(text: Editable, start: Int, end: Int) {
        val lineEnd = (end + 1).coerceAtMost(text.length)
        text.getSpans(start, lineEnd, Any::class.java).filter { text.hasParagraphFlag(it) }.forEach { span ->
            val spanStart = text.getSpanStart(span)
            val spanEnd = text.getSpanEnd(span)
            val flags = text.getSpanFlags(span)
            when {
                spanStart >= start && spanEnd <= lineEnd -> text.removeSpan(span)
                // The heading of the line above grew over the new line.
                spanStart < start && spanEnd > start -> text.setSpan(span, spanStart, start, flags)
                // The heading of the line below grew over it.
                spanStart in start until lineEnd && spanEnd > lineEnd -> text.setSpan(span, lineEnd, spanEnd, flags)
            }
        }
        InlineFormatter.clear(text, start, end)
        InlineFormatter.setColor(text, start, end, null)
    }

    /**
     * After an edit: every token stands alone on its line and has a line break
     * after it. Text typed right before or after a recording goes to a line of
     * its own; a line break that was deleted in front of one comes back.
     */
    fun keepAlone(text: Editable) {
        for (token in RecordingToken.findAll(text).asReversed()) {
            if (token.end == text.length || text[token.end] != '\n') text.insert(token.end, "\n")
            if (token.start > 0 && text[token.start - 1] != '\n') text.insert(token.start, "\n")
        }
    }

    /** Takes the lines of the recordings [uuids] out of the text. */
    fun remove(text: Editable, uuids: Set<String>) {
        while (true) {
            val token = RecordingToken.findAll(text).lastOrNull { it.uuid in uuids } ?: return
            val range = RecordingToken.lineRangeOf(text, token)
            text.delete(range.first, range.last + 1)
        }
    }

    /**
     * Where a caret at [caret] goes if that is on a recording line, a fold's token line or inside a closed fold: on past it
     * in the direction it was moving ([cameFrom] is where it stood before).
     * Returns [caret] itself when it is not on such a line.
     */
    fun caretOffLine(text: Spanned, caret: Int, cameFrom: Int): Int {
        // The widest range the caret is in: a closed fold is one range from its first line to its last.
        val spans = text.getSpans(caret, caret, NoCaretSpan::class.java)
            .filter { caret >= text.getSpanStart(it) && caret <= text.getSpanEnd(it) }
        if (spans.isEmpty()) return caret
        val start = spans.minOf { text.getSpanStart(it) }
        val end = spans.maxOf { text.getSpanEnd(it) }
        val above = start - 1
        val below = end + 1
        return when {
            cameFrom > end && above >= 0 -> above
            below <= text.length -> below
            above >= 0 -> above
            else -> caret
        }
    }

    /**
     * What an edit means for the recordings in the text. [before] is the text
     * before the edit, which replaced [removedLength] characters at [start] by
     * [inserted]. Returns `null` when the edit takes no recording out.
     *
     * A recording is taken out when the edit removes any of its token, and also
     * by a backspace at the start of the line beneath it, which is how "delete
     * the thing above" is typed.
     */
    fun removalBy(before: String, start: Int, removedLength: Int, inserted: CharSequence): Removal? {
        if (removedLength <= 0) return null
        val removedEnd = start + removedLength
        val isBackspaceOnLineBreak = removedLength == 1 && inserted.isEmpty() && before[start] == '\n'
        val hit = RecordingToken.findAll(before).filter { token ->
            (start < token.end && removedEnd > token.start) || (isBackspaceOnLineBreak && start == token.end)
        }
        if (hit.isEmpty()) return null
        var from = start
        var to = removedEnd
        hit.forEach { token ->
            val line = RecordingToken.lineRangeOf(before, token)
            from = minOf(from, line.first)
            to = maxOf(to, line.last + 1)
        }
        return Removal(hit.mapTo(mutableSetOf()) { it.uuid }, from, to, inserted.toString())
    }
}
