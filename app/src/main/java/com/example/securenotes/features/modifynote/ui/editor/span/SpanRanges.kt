package com.example.securenotes.features.modifynote.ui.editor.span

import android.graphics.Typeface
import android.text.Spannable
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import com.example.securenotes.features.modifynote.ui.editor.marker.MarkerDerivedSpan
import com.example.securenotes.features.modifynote.ui.editor.model.CharFormat
import com.example.securenotes.features.modifynote.ui.editor.model.InlineStyle

/**
 * Right edge inclusive so typing at the end of a styled word continues the style;
 * left edge exclusive so typing before it does not.
 */
internal const val INLINE_SPAN_FLAG = Spanned.SPAN_EXCLUSIVE_INCLUSIVE

/**
 * `SPAN_PARAGRAPH` (0x33) is one value of the point/mark bits that every span
 * has, not a separate bit, so it must be compared after masking.
 */
internal fun Spanned.hasParagraphFlag(span: Any): Boolean =
    (getSpanFlags(span) and Spanned.SPAN_POINT_MARK_MASK) == Spanned.SPAN_PARAGRAPH

/**
 * One kind of inline span (bold, a specific color, ...), so the range operations
 * below are written once for all of them.
 */
internal class InlineSpanKind(
    /** True for spans of this kind. */
    val matches: (Any) -> Boolean,
    /** Creates a new span of this kind. */
    val create: () -> Any,
) {
    companion object {
        fun of(style: InlineStyle): InlineSpanKind = when (style) {
            InlineStyle.BOLD -> styleKind(Typeface.BOLD)
            InlineStyle.ITALIC -> styleKind(Typeface.ITALIC)
            InlineStyle.UNDERLINE -> InlineSpanKind({ it is UnderlineSpan }, { UnderlineSpan() })
            InlineStyle.STRIKETHROUGH -> InlineSpanKind({ it is StrikethroughSpan }, { StrikethroughSpan() })
        }

        /** Spans of exactly this color. */
        fun color(argb: Int): InlineSpanKind = InlineSpanKind(
            matches = { it is ForegroundColorSpan && it.foregroundColor == argb },
            create = { ForegroundColorSpan(argb) },
        )

        /** Any color span, for removing whatever color is there. */
        val anyColor: InlineSpanKind = InlineSpanKind({ it is ForegroundColorSpan }, { error("not creatable") })

        private fun styleKind(style: Int) = InlineSpanKind(
            matches = { it is StyleSpan && it.style == style },
            create = { StyleSpan(style) },
        )
    }
}

/**
 * Range operations on user-applied inline spans. Spans the user did not apply are
 * ignored everywhere: the IME's composing underline, list-marker rendering spans,
 * and the paragraph-wide bold that is part of a heading.
 */
internal object SpanRanges {

    fun isUserInlineSpan(text: Spanned, span: Any): Boolean {
        if (span is MarkerDerivedSpan) return false
        val isComposing = (text.getSpanFlags(span) and Spanned.SPAN_COMPOSING) != 0
        return !isComposing && !text.hasParagraphFlag(span)
    }

    /** User inline spans of [kind] that overlap or touch `[start, end]`. */
    fun spansTouching(text: Spanned, start: Int, end: Int, kind: InlineSpanKind): List<Any> {
        val from = (start - 1).coerceAtLeast(0)
        val to = (end + 1).coerceAtMost(text.length)
        return text.getSpans(from, to, Any::class.java).filter { span ->
            kind.matches(span) && isUserInlineSpan(text, span) &&
                text.getSpanEnd(span) >= start && text.getSpanStart(span) <= end
        }
    }

    /** True if spans of [kind] together cover all of `[start, end)` with no gap. */
    fun isCovered(text: Spanned, start: Int, end: Int, kind: InlineSpanKind): Boolean {
        if (end <= start) return false
        val ranges = spansTouching(text, start, end, kind)
            .map { text.getSpanStart(it) to text.getSpanEnd(it) }
            .sortedBy { it.first }
        var covered = start
        for ((s, e) in ranges) {
            if (s > covered) return false
            if (e > covered) covered = e
            if (covered >= end) return true
        }
        return false
    }

    /** Adds [kind] over `[start, end)`, merged with any touching span of the same kind. */
    fun add(text: Spannable, start: Int, end: Int, kind: InlineSpanKind) {
        if (end <= start) return
        var mergedStart = start
        var mergedEnd = end
        spansTouching(text, start, end, kind).forEach { span ->
            mergedStart = minOf(mergedStart, text.getSpanStart(span))
            mergedEnd = maxOf(mergedEnd, text.getSpanEnd(span))
            text.removeSpan(span)
        }
        text.setSpan(kind.create(), mergedStart, mergedEnd, INLINE_SPAN_FLAG)
    }

    /** Removes [kind] from `[start, end)`, keeping the parts of each span outside the range. */
    fun remove(text: Spannable, start: Int, end: Int, kind: InlineSpanKind) {
        if (end <= start) return
        spansTouching(text, start, end, kind).forEach { span ->
            val s = text.getSpanStart(span)
            val e = text.getSpanEnd(span)
            if (e <= start || s >= end) return@forEach // only touching, not overlapping
            text.removeSpan(span)
            if (s < start) text.setSpan(copyOf(span), s, start, INLINE_SPAN_FLAG)
            if (e > end) text.setSpan(copyOf(span), end, e, INLINE_SPAN_FLAG)
        }
    }

    /**
     * The format of every character in `[start, end)`, read in one pass over the
     * spans there (not one span query per character).
     */
    fun formatsOf(text: Spanned, start: Int, end: Int): List<CharFormat> {
        if (end <= start) return emptyList()
        val spans = text.getSpans(start, end, Any::class.java).filter { isUserInlineSpan(text, it) }
        val styles = List(end - start) { mutableSetOf<InlineStyle>() }
        val colors = arrayOfNulls<Int>(end - start)
        spans.forEach { span ->
            val from = text.getSpanStart(span).coerceAtLeast(start) - start
            val to = text.getSpanEnd(span).coerceAtMost(end) - start
            val style = styleOf(span)
            for (i in from until to) {
                if (style != null) styles[i] += style
                if (span is ForegroundColorSpan) colors[i] = span.foregroundColor
            }
        }
        return List(end - start) { CharFormat(styles[it], colors[it]) }
    }

    /** The color of the first user color span covering `[start, end)`, if any. */
    fun colorAt(text: Spanned, start: Int, end: Int): Int? =
        text.getSpans(start, end, ForegroundColorSpan::class.java)
            .filter { isUserInlineSpan(text, it) }
            .firstOrNull { text.getSpanStart(it) <= start && text.getSpanEnd(it) >= end }
            ?.foregroundColor

    private fun styleOf(span: Any): InlineStyle? = when (span) {
        is StyleSpan -> when (span.style) {
            Typeface.BOLD -> InlineStyle.BOLD
            Typeface.ITALIC -> InlineStyle.ITALIC
            else -> null
        }
        is UnderlineSpan -> InlineStyle.UNDERLINE
        is StrikethroughSpan -> InlineStyle.STRIKETHROUGH
        else -> null
    }

    private fun copyOf(span: Any): Any = when (span) {
        is StyleSpan -> StyleSpan(span.style)
        is UnderlineSpan -> UnderlineSpan()
        is StrikethroughSpan -> StrikethroughSpan()
        is ForegroundColorSpan -> ForegroundColorSpan(span.foregroundColor)
        else -> error("Unsupported inline span: ${span::class.java.simpleName}")
    }
}
