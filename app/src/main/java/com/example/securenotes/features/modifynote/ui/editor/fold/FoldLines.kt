package com.example.securenotes.features.modifynote.ui.editor.fold

import android.graphics.Canvas
import android.graphics.Paint
import android.text.Editable
import android.text.Spanned
import android.text.style.LineBackgroundSpan
import android.text.style.LineHeightSpan
import android.view.View
import com.example.securenotes.features.modifynote.ui.editor.marker.MarkerDerivedSpan
import com.example.securenotes.features.modifynote.ui.editor.marker.MarkerHideColorSpan
import com.example.securenotes.features.modifynote.ui.editor.marker.MarkerHideSizeSpan
import com.example.securenotes.shared.data.richtext.FoldToken

/** What is shown over a fold's header line. */
data class FoldHeader(
    /** The fold's place among the folds of the note, from 0. */
    val index: Int,
    val title: String,
    val isOpen: Boolean,
    /** Marked as "about to be deleted": Backspace was pressed once right after it. */
    val isMarked: Boolean,
)

/** A caret never stands inside this range; it moves on past it. */
class NoCaretSpan : MarkerDerivedSpan

/**
 * Marks a fold's header line and makes it [heightPx] tall: the room for the
 * short line with its arrow, which is drawn over it like a recording's item.
 */
class FoldLineSpan internal constructor(
    val header: FoldHeader,
    val heightPx: Int,
) : LineHeightSpan, MarkerDerivedSpan {

    override fun chooseHeight(text: CharSequence, start: Int, end: Int, spanstartv: Int, lineHeight: Int, fm: Paint.FontMetricsInt) {
        fm.top = -heightPx
        fm.ascent = -heightPx
        fm.descent = 0
        fm.bottom = 0
    }
}

/** Lines that take [heightPx] of room and show nothing: the lines of a closed fold (0), the end line of an open one. */
class EmptyLinesSpan internal constructor(private val heightPx: Int) : LineHeightSpan, MarkerDerivedSpan {

    override fun chooseHeight(text: CharSequence, start: Int, end: Int, spanstartv: Int, lineHeight: Int, fm: Paint.FontMetricsInt) {
        fm.top = -heightPx
        fm.ascent = -heightPx
        fm.descent = 0
        fm.bottom = 0
    }
}

/** A faint bar at the side of the lines of an open fold, so it is seen where the fold ends. */
class FoldBodySpan internal constructor(private val color: Int, private val widthPx: Int) : LineBackgroundSpan, MarkerDerivedSpan {

    override fun drawBackground(
        canvas: Canvas, paint: Paint, left: Int, right: Int, top: Int, baseline: Int, bottom: Int,
        text: CharSequence, start: Int, end: Int, lineNumber: Int,
    ) {
        val savedColor = paint.color
        val savedStyle = paint.style
        paint.color = color
        paint.style = Paint.Style.FILL
        canvas.drawRect(left.toFloat(), top.toFloat(), (left + widthPx).toFloat(), bottom.toFloat(), paint)
        canvas.drawRect((right - widthPx).toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat(), paint)
        paint.color = savedColor
        paint.style = savedStyle
    }
}

/**
 * The folds of one editor: puts the spans that hide the tokens, keep room for
 * each short line, and hide the lines of the closed folds.
 */
class FoldLines(view: View) {

    private val density = view.resources.displayMetrics.density

    /** How tall each header's line is, by its short line, once the item over it was measured. */
    private val heights = mutableMapOf<String, Int>()
    private val heightBeforeMeasuring = (HEIGHT_BEFORE_MEASURING_DP * density).toInt()
    private val endLineHeight = (END_LINE_DP * density).toInt()
    private val barWidth = (BAR_DP * density).toInt().coerceAtLeast(1)

    /** Returns `true` if the height changed, so the spans have to be put again with [render]. */
    fun setHeight(title: String, heightPx: Int): Boolean = heights.put(title, heightPx) != heightPx

    /**
     * Puts the spans of every fold. Call it right after the list spans were
     * put, and before the recording lines. Returns the ranges that are hidden
     * (the lines of the closed folds), for the recordings to stay out of.
     */
    fun render(text: Editable, markedIndex: Int?): List<IntRange> {
        val hidden = mutableListOf<IntRange>()
        val flag = Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        FoldToken.findAll(text).forEachIndexed { index, fold ->
            val header = FoldHeader(index, fold.title, fold.isOpen, isMarked = index == markedIndex)
            text.setSpan(FoldLineSpan(header, heights[fold.title] ?: heightBeforeMeasuring), fold.headerStart, fold.headerEnd, flag)
            hide(text, fold.headerStart, fold.headerEnd)
            if (fold.isOpen) {
                text.setSpan(NoCaretSpan(), fold.headerStart, fold.headerEnd, flag)
                text.setSpan(NoCaretSpan(), fold.endStart, fold.endEnd, flag)
                text.setSpan(EmptyLinesSpan(endLineHeight), fold.endStart, fold.endEnd, flag)
                hide(text, fold.endStart, fold.endEnd)
                text.setSpan(FoldBodySpan(BAR_COLOR, barWidth), fold.bodyStart, fold.endEnd, flag)
            } else {
                // Bullets and numbers are drawn by spans of their own, which would still draw them.
                text.getSpans(fold.bodyStart, fold.endEnd, MarkerDerivedSpan::class.java)
                    .filter { text.getSpanStart(it) >= fold.bodyStart }
                    .forEach(text::removeSpan)
                text.setSpan(NoCaretSpan(), fold.headerStart, fold.endEnd, flag)
                text.setSpan(EmptyLinesSpan(0), fold.bodyStart, fold.endEnd, flag)
                hide(text, fold.bodyStart, fold.endEnd)
                hidden += fold.bodyStart..fold.endEnd
            }
        }
        return hidden
    }

    private fun hide(text: Editable, start: Int, end: Int) {
        if (end <= start) return
        text.setSpan(MarkerHideSizeSpan(), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        text.setSpan(MarkerHideColorSpan(), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }

    private companion object {
        const val HEIGHT_BEFORE_MEASURING_DP = 64
        const val END_LINE_DP = 8
        const val BAR_DP = 2

        /** Nocturne.primary, faint. */
        const val BAR_COLOR = 0x55CDBDFF
    }
}
