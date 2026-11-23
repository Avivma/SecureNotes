package com.example.securenotes.features.modifynote.ui.editor.span

import android.graphics.Typeface
import android.text.Editable
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import com.example.securenotes.features.modifynote.ui.editor.marker.MarkerRenderer
import com.example.securenotes.features.modifynote.ui.editor.model.HeadingLevel
import com.example.securenotes.features.modifynote.ui.editor.model.InlineStyle
import com.example.securenotes.shared.data.richtext.SpanData

/**
 * Converts between the Android spans on the editor text and the stored
 * [SpanData] list.
 *
 * Lists are not spans: they live in the text as `- ` / `N. ` markers and are
 * drawn by [MarkerRenderer]. [SpanData.Bullet] and [SpanData.Ordered] only exist
 * in notes saved before that change, and are turned into markers on load by
 * `MarkerMigration`, so they are ignored here.
 */
internal object SpanCodec {

    fun extract(text: Editable): List<SpanData> {
        val result = mutableListOf<SpanData>()
        text.getSpans(0, text.length, Any::class.java)
            .filter { SpanRanges.isUserInlineSpan(text, it) }
            .forEach { span ->
                val s = text.getSpanStart(span)
                val e = text.getSpanEnd(span)
                if (s < 0 || e <= s) return@forEach
                toSpanData(span, s, e)?.let(result::add)
            }
        HeadingSpans.all(text).forEach { (level, s, e) ->
            result += when (level) {
                HeadingLevel.H1 -> SpanData.H1(s, e)
                HeadingLevel.H2 -> SpanData.H2(s, e)
            }
        }
        // getSpans() order is not guaranteed; sort so equal content compares equal.
        result.sortWith(compareBy({ it.start }, { it.end }, { it::class.simpleName }))
        return result
    }

    /** Applies [spans] to [text]. Call [clear] first. */
    fun apply(text: Editable, spans: List<SpanData>) {
        val length = text.length
        spans.forEach { span ->
            val s = span.start.coerceIn(0, length)
            val e = span.end.coerceIn(0, length)
            if (e < s) return@forEach
            when (span) {
                is SpanData.Bold -> addInline(text, s, e, InlineStyle.BOLD)
                is SpanData.Italic -> addInline(text, s, e, InlineStyle.ITALIC)
                is SpanData.Underline -> addInline(text, s, e, InlineStyle.UNDERLINE)
                is SpanData.Strike -> addInline(text, s, e, InlineStyle.STRIKETHROUGH)
                is SpanData.Color -> SpanRanges.add(text, s, e, InlineSpanKind.color(span.argb))
                is SpanData.H1 -> HeadingSpans.apply(text, TextLines.paragraphAt(text, s), HeadingLevel.H1)
                is SpanData.H2 -> HeadingSpans.apply(text, TextLines.paragraphAt(text, s), HeadingLevel.H2)
                is SpanData.Bullet, is SpanData.Ordered -> Unit
            }
        }
    }

    /**
     * Removes every formatting span. Search highlights (`BackgroundColorSpan`)
     * are deliberately left alone so they survive undo/redo.
     */
    fun clear(text: Editable) {
        MarkerRenderer.stripMarkerSpans(text)
        listOf(
            StyleSpan::class.java,
            UnderlineSpan::class.java,
            StrikethroughSpan::class.java,
            ForegroundColorSpan::class.java,
            RelativeSizeSpan::class.java,
        ).forEach { kind -> text.getSpans(0, text.length, kind).forEach(text::removeSpan) }
    }

    private fun addInline(text: Editable, start: Int, end: Int, style: InlineStyle) =
        SpanRanges.add(text, start, end, InlineSpanKind.of(style))

    private fun toSpanData(span: Any, s: Int, e: Int): SpanData? = when (span) {
        is StyleSpan -> when (span.style) {
            Typeface.BOLD -> SpanData.Bold(s, e)
            Typeface.ITALIC -> SpanData.Italic(s, e)
            else -> null
        }
        is UnderlineSpan -> SpanData.Underline(s, e)
        is StrikethroughSpan -> SpanData.Strike(s, e)
        is ForegroundColorSpan -> SpanData.Color(s, e, span.foregroundColor)
        else -> null
    }
}
