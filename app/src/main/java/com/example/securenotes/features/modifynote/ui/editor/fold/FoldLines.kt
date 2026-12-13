package com.example.securenotes.features.modifynote.ui.editor.fold

import android.graphics.Paint
import android.text.Editable
import android.text.Spanned
import android.text.style.LeadingMarginSpan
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

/**
 * The sizes of a fold's frame, in dp. A fold is a card that reaches a little
 * past the text at both sides. A closed one holds only the short line; an open
 * one also holds a panel, in the colour of the page, with the fold's lines.
 */
object FoldFrame {
    /** How far the card reaches past the text at each side. */
    const val SIDE_DP = 12

    /** Free room above and below the card. */
    const val GAP_DP = 4

    /** The card's edge around the panel of an open fold. */
    const val RIM_DP = 6

    /** Room inside the panel above its first line and below its last. */
    const val PANEL_PAD_DP = 10

    /**
     * The lines of an open fold stand this much further in than the text
     * around them, at the side they start from. Only that side: Android has no
     * way to set single lines in at their far side.
     */
    const val INDENT_DP = 6

    const val CARD_RADIUS_DP = 16
    const val PANEL_RADIUS_DP = 12
}

/** A caret never stands inside this range; it moves on past it. */
class NoCaretSpan : MarkerDerivedSpan

/**
 * Marks a fold's header line and makes it [heightPx] tall: the room for the
 * short line with its arrow, which is drawn over it like a recording's item.
 */
class FoldLineSpan internal constructor(
    val header: FoldHeader,
    /** The room the item over the line asked for. */
    val itemHeightPx: Int,
    /** How tall the line is: an open fold adds the room between the short line and its first line. */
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

/** Sets the lines of an open fold in from the edge of their panel. */
class FoldIndentSpan internal constructor(px: Int) : LeadingMarginSpan.Standard(px), MarkerDerivedSpan

/** Covers an open fold, from its header to its end token: where its card and panel are drawn. */
class OpenFoldSpan internal constructor() : MarkerDerivedSpan

/**
 * The folds of one editor: puts the spans that hide the tokens, keep room for
 * each short line, and hide the lines of the closed folds.
 */
class FoldLines(view: View) {

    private val density = view.resources.displayMetrics.density

    /** How tall each header's line is, by its short line, once the item over it was measured. */
    private val heights = mutableMapOf<String, Int>()
    private val heightBeforeMeasuring = (HEIGHT_BEFORE_MEASURING_DP * density).toInt()
    private val indent = (FoldFrame.INDENT_DP * density).toInt()

    /** Under the short line of an open fold: the panel's room above its first line, in place of the free room. */
    private val openHeaderExtra = ((FoldFrame.PANEL_PAD_DP - FoldFrame.GAP_DP) * density).toInt()

    /** The end line of an open fold: the rest of the panel, the card's edge, and the free room under the card. */
    private val endLineHeight = ((FoldFrame.PANEL_PAD_DP + FoldFrame.RIM_DP + FoldFrame.GAP_DP) * density).toInt()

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
            val itemHeight = heights[fold.title] ?: heightBeforeMeasuring
            val lineHeight = if (fold.isOpen) itemHeight + openHeaderExtra else itemHeight
            text.setSpan(FoldLineSpan(header, itemHeight, lineHeight), fold.headerStart, fold.headerEnd, flag)
            hide(text, fold.headerStart, fold.headerEnd)
            if (fold.isOpen) {
                text.setSpan(NoCaretSpan(), fold.headerStart, fold.headerEnd, flag)
                text.setSpan(NoCaretSpan(), fold.endStart, fold.endEnd, flag)
                text.setSpan(EmptyLinesSpan(endLineHeight), fold.endStart, fold.endEnd, flag)
                hide(text, fold.endStart, fold.endEnd)
                text.setSpan(OpenFoldSpan(), fold.headerStart, fold.endEnd, flag)
                // Before the list spans, so a bullet or a number moves in with its line.
                if (fold.endStart > fold.bodyStart) {
                    text.setSpan(FoldIndentSpan(indent), fold.bodyStart, fold.endStart, flag or FIRST_AMONG_SPANS)
                }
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
        const val FIRST_AMONG_SPANS = 1 shl Spanned.SPAN_PRIORITY_SHIFT
    }
}
