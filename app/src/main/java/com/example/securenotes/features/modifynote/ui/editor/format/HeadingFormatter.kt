package com.example.securenotes.features.modifynote.ui.editor.format

import android.text.Editable
import android.text.Spannable
import android.text.Spanned
import com.example.securenotes.features.modifynote.ui.editor.direction.LineDirection
import com.example.securenotes.features.modifynote.ui.editor.model.HeadingLevel
import com.example.securenotes.features.modifynote.ui.editor.span.HeadingSpans
import com.example.securenotes.features.modifynote.ui.editor.span.TextLines
import com.example.securenotes.shared.data.richtext.RecordingToken

/** Headings are per line: they apply to every line a selection or caret touches. */
internal object HeadingFormatter {

    fun levelAt(text: Spanned, position: Int): HeadingLevel? =
        HeadingSpans.levelOf(text, TextLines.paragraphAt(text, position))

    /** Sets every touched line to [level]; `null` makes them normal paragraphs. */
    fun set(text: Spannable, start: Int, end: Int, level: HeadingLevel?) {
        TextLines.paragraphsIn(text, start, end).forEach { paragraph ->
            // A recording placed in the text is not a heading.
            if (RecordingToken.isLine(text, paragraph.start, paragraph.contentEnd)) return@forEach
            HeadingSpans.remove(text, paragraph)
            if (level != null) HeadingSpans.apply(text, paragraph, level)
        }
    }

    /**
     * Markdown shortcut: `# ` or `## ` typed at the start of a line becomes H1 / H2.
     * [spacePos] is where the space was just typed. Returns true if it converted.
     */
    fun applyShortcut(text: Editable, spacePos: Int): Boolean {
        val lineStart = TextLines.lineStart(text, spacePos)
        // A right-to-left line may start with the invisible direction mark; keep it.
        val typedStart = if (text[lineStart] == LineDirection.RTL_MARK) lineStart + 1 else lineStart
        val level = when (text.subSequence(typedStart, spacePos + 1).toString()) {
            "# " -> HeadingLevel.H1
            "## " -> HeadingLevel.H2
            else -> return false
        }
        text.delete(typedStart, spacePos + 1)
        set(text, lineStart, lineStart, level)
        return true
    }
}
