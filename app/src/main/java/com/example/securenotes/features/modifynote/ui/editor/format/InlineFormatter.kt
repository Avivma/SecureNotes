package com.example.securenotes.features.modifynote.ui.editor.format

import android.text.Spannable
import android.text.Spanned
import com.example.securenotes.features.modifynote.ui.editor.model.CharFormat
import com.example.securenotes.features.modifynote.ui.editor.model.InlineStyle
import com.example.securenotes.features.modifynote.ui.editor.span.InlineSpanKind
import com.example.securenotes.features.modifynote.ui.editor.span.SpanRanges

/** Inline styles and text color over a character range `[start, end)`. */
internal object InlineFormatter {

    fun isActive(text: Spanned, start: Int, end: Int, style: InlineStyle): Boolean =
        SpanRanges.isCovered(text, start, end, InlineSpanKind.of(style))

    /** Removes [style] if it already covers the whole range, otherwise applies it to all of it. */
    fun toggle(text: Spannable, start: Int, end: Int, style: InlineStyle) =
        set(text, start, end, style, enabled = !isActive(text, start, end, style))

    fun set(text: Spannable, start: Int, end: Int, style: InlineStyle, enabled: Boolean) {
        val kind = InlineSpanKind.of(style)
        if (enabled) SpanRanges.add(text, start, end, kind) else SpanRanges.remove(text, start, end, kind)
    }

    fun colorAt(text: Spanned, start: Int, end: Int): Int? = SpanRanges.colorAt(text, start, end)

    /** Replaces any color on the range. [argb] `null` restores the default color. */
    fun setColor(text: Spannable, start: Int, end: Int, argb: Int?) {
        SpanRanges.remove(text, start, end, InlineSpanKind.anyColor)
        if (argb != null) SpanRanges.add(text, start, end, InlineSpanKind.color(argb))
    }

    /** Removes every inline style from the range. The color stays; it has its own reset swatch. */
    fun clear(text: Spannable, start: Int, end: Int) =
        InlineStyle.entries.forEach { set(text, start, end, it, enabled = false) }

    /** The format of the character at [index], or plain if there is none. */
    fun formatAt(text: Spanned, index: Int): CharFormat =
        if (index in 0 until text.length) SpanRanges.formatsOf(text, index, index + 1).single() else CharFormat.PLAIN

    fun formatsOf(text: Spanned, start: Int, end: Int): List<CharFormat> = SpanRanges.formatsOf(text, start, end)

    /** Makes every character of `[start, end)` look exactly like [format]. */
    fun applyFormat(text: Spannable, start: Int, end: Int, format: CharFormat) {
        InlineStyle.entries.forEach { set(text, start, end, it, enabled = it in format.styles) }
        setColor(text, start, end, format.color)
    }

    /** Applies [formats] to consecutive characters from [start], one run of equal formats at a time. */
    fun applyFormats(text: Spannable, start: Int, formats: List<CharFormat>) {
        var runStart = 0
        while (runStart < formats.size) {
            var runEnd = runStart + 1
            while (runEnd < formats.size && formats[runEnd] == formats[runStart]) runEnd++
            applyFormat(text, start + runStart, start + runEnd, formats[runStart])
            runStart = runEnd
        }
    }
}
