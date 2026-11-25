package com.example.securenotes.features.modifynote.ui.editor.direction

import android.text.Editable
import com.example.securenotes.features.modifynote.ui.editor.marker.MarkerParser
import com.example.securenotes.features.modifynote.ui.editor.span.Paragraph
import com.example.securenotes.features.modifynote.ui.editor.span.TextLines

/**
 * Keeps a new empty line in the direction of the line above it.
 *
 * The editor picks each line's direction from that line's own letters
 * (`TEXT_DIRECTION_ANY_RTL`). An empty line has no letters, so it started
 * left-to-right even right after a Hebrew line, and a new list item drew its
 * bullet on the wrong side. Android has no span for paragraph direction, so
 * Enter on a right-to-left line puts an invisible right-to-left mark (U+200F)
 * where the new line's content starts. Once the line has letters of its own,
 * the mark is removed and those letters decide the direction. If those letters
 * are erased again, the mark comes back.
 */
internal object LineDirection {

    const val RTL_MARK = '‏'

    /**
     * Enter was just pressed and the caret is at [caret], at the start of the new
     * line's content. Adds the mark if the line above is right-to-left and the new
     * line has no letters. Returns the new caret position, or `null` if nothing changed.
     */
    fun continueFromLineAbove(text: Editable, caret: Int): Int? {
        val line = TextLines.paragraphAt(text, caret)
        if (line.start == 0 || hasOwnLetters(text, line) || hasMark(text, line)) return null
        val above = TextLines.paragraphAt(text, line.start - 1)
        if (!isRtl(text, above)) return null
        val at = contentStart(text, line)
        text.insert(at, RTL_MARK.toString())
        return if (caret >= at) caret + 1 else caret
    }

    /** Removes the mark from lines in `[start, end]` that now have letters of their own. */
    fun removeFromWrittenLines(text: Editable, start: Int, end: Int) {
        TextLines.paragraphsIn(text, start.coerceIn(0, text.length), end.coerceIn(0, text.length))
            .asReversed()
            .filter { hasOwnLetters(text, it) }
            .forEach { line ->
                for (i in line.contentEnd - 1 downTo line.start) {
                    if (text[i] == RTL_MARK) text.delete(i, i + 1)
                }
            }
    }

    /**
     * The mark is invisible, so a backspace that deleted only the mark would look
     * like it did nothing. Deletes the character before it as well. [deleted] is
     * what a deletion at [at] removed. Returns the new caret, or `null` if nothing changed.
     */
    fun onDeleted(text: Editable, deleted: CharSequence, at: Int): Int? {
        if (deleted.length != 1 || deleted[0] != RTL_MARK || at <= 0 || at > text.length) return null
        text.delete(at - 1, at)
        return at - 1
    }

    /**
     * A deletion at [at] removed [deleted]. If that erased the last letters of a
     * right-to-left line, the line gets the mark so it stays on the right side
     * while empty. Returns the new caret, or `null` if nothing changed.
     */
    fun keepWhenLettersErased(text: Editable, deleted: CharSequence, at: Int): Int? {
        if (at > text.length || '\n' in deleted || deleted.none(::isRtlChar)) return null
        val line = TextLines.paragraphAt(text, at)
        if (hasOwnLetters(text, line) || hasMark(text, line)) return null
        val markAt = contentStart(text, line)
        text.insert(markAt, RTL_MARK.toString())
        return if (at >= markAt) at + 1 else at
    }

    /** True if `[start, end)` holds nothing but marks, e.g. an "empty" list item. */
    fun isBlank(text: CharSequence, start: Int, end: Int): Boolean =
        (start until end).all { text[it] == RTL_MARK }

    /** The first position after the line's list marker, if it has one. */
    private fun contentStart(text: CharSequence, line: Paragraph): Int =
        MarkerParser.lineMarkerAt(text, line.start)?.markerEnd ?: line.start

    /** Same rule as `TEXT_DIRECTION_ANY_RTL`: any right-to-left character makes the line RTL. */
    private fun isRtl(text: CharSequence, line: Paragraph): Boolean =
        (line.start until line.contentEnd).any { isRtlChar(text[it]) }

    private fun hasOwnLetters(text: CharSequence, line: Paragraph): Boolean =
        (line.start until line.contentEnd).any { text[it] != RTL_MARK && isStrong(text[it]) }

    private fun hasMark(text: CharSequence, line: Paragraph): Boolean =
        (line.start until line.contentEnd).any { text[it] == RTL_MARK }

    private fun isRtlChar(c: Char): Boolean = when (Character.getDirectionality(c)) {
        Character.DIRECTIONALITY_RIGHT_TO_LEFT,
        Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC -> true
        else -> false
    }

    private fun isStrong(c: Char): Boolean =
        isRtlChar(c) || Character.getDirectionality(c) == Character.DIRECTIONALITY_LEFT_TO_RIGHT
}
