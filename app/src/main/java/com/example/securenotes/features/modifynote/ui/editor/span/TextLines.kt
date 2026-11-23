package com.example.securenotes.features.modifynote.ui.editor.span

/**
 * One line of text. [end] is the position after the trailing `\n` (or the text
 * length for the last line), which is the boundary Android requires for
 * `SPAN_PARAGRAPH` spans. [contentEnd] excludes the `\n`.
 */
internal data class Paragraph(val start: Int, val contentEnd: Int, val end: Int) {
    val isEmpty: Boolean get() = contentEnd == start
}

/** Line arithmetic over plain text. */
internal object TextLines {

    fun lineStart(text: CharSequence, position: Int): Int {
        var i = position.coerceIn(0, text.length)
        while (i > 0 && text[i - 1] != '\n') i--
        return i
    }

    fun lineContentEnd(text: CharSequence, position: Int): Int {
        var i = position.coerceIn(0, text.length)
        while (i < text.length && text[i] != '\n') i++
        return i
    }

    fun paragraphAt(text: CharSequence, position: Int): Paragraph {
        val start = lineStart(text, position)
        val contentEnd = lineContentEnd(text, start)
        val end = if (contentEnd < text.length) contentEnd + 1 else contentEnd
        return Paragraph(start, contentEnd, end)
    }

    /** Every paragraph that `[start, end]` touches, in order. */
    fun paragraphsIn(text: CharSequence, start: Int, end: Int): List<Paragraph> {
        val result = mutableListOf<Paragraph>()
        var paragraph = paragraphAt(text, start)
        val last = end.coerceIn(0, text.length)
        while (true) {
            result += paragraph
            if (paragraph.contentEnd >= text.length || paragraph.contentEnd >= last) break
            paragraph = paragraphAt(text, paragraph.end)
        }
        return result
    }

    fun lineText(text: CharSequence, paragraph: Paragraph): String =
        text.subSequence(paragraph.start, paragraph.contentEnd).toString()
}
