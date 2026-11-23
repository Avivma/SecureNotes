package com.example.securenotes.features.modifynote.ui.editor.span

import android.graphics.Typeface
import android.text.Spannable
import android.text.Spanned
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import com.example.securenotes.features.modifynote.ui.editor.model.HeadingLevel

/**
 * A heading is two paragraph spans over one line: a [RelativeSizeSpan] for the
 * size and a bold [StyleSpan] for the weight. Both carry `SPAN_PARAGRAPH`, which
 * is how the heading's bold is told apart from bold the user applied.
 */
internal object HeadingSpans {

    private const val PARAGRAPH_FLAG = Spanned.SPAN_PARAGRAPH

    fun levelOf(text: Spanned, paragraph: Paragraph): HeadingLevel? {
        val sizes = sizeSpans(text, paragraph).map { it.sizeChange }
        return HeadingLevel.entries.firstOrNull { it.sizeFactor in sizes }
    }

    /**
     * Applies [level] to [paragraph]. On an empty last line the spans have zero
     * length, and Android extends them over the text typed there next.
     */
    fun apply(text: Spannable, paragraph: Paragraph, level: HeadingLevel) {
        if (paragraph.end < paragraph.start) return
        text.setSpan(RelativeSizeSpan(level.sizeFactor), paragraph.start, paragraph.end, PARAGRAPH_FLAG)
        text.setSpan(StyleSpan(Typeface.BOLD), paragraph.start, paragraph.end, PARAGRAPH_FLAG)
    }

    fun remove(text: Spannable, paragraph: Paragraph) {
        sizeSpans(text, paragraph).forEach(text::removeSpan)
        text.getSpans(paragraph.start, paragraph.end, StyleSpan::class.java)
            .filter { isParagraphSpan(text, it) }
            .forEach(text::removeSpan)
    }

    /** Every heading in the text, as (level, paragraph-start, paragraph-end). */
    fun all(text: Spanned): List<Triple<HeadingLevel, Int, Int>> =
        text.getSpans(0, text.length, RelativeSizeSpan::class.java)
            .filter { isParagraphSpan(text, it) }
            .mapNotNull { span ->
                val level = HeadingLevel.entries.firstOrNull { it.sizeFactor == span.sizeChange }
                level?.let { Triple(it, text.getSpanStart(span), text.getSpanEnd(span)) }
            }

    private fun sizeSpans(text: Spanned, paragraph: Paragraph): List<RelativeSizeSpan> =
        text.getSpans(paragraph.start, paragraph.end, RelativeSizeSpan::class.java)
            .filter { isParagraphSpan(text, it) }

    private fun isParagraphSpan(text: Spanned, span: Any): Boolean = text.hasParagraphFlag(span)
}
