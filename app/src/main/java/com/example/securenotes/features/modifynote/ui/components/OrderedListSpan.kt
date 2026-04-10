package com.example.securenotes.features.modifynote.ui.components

import android.graphics.Canvas
import android.graphics.Paint
import android.text.Layout
import android.text.style.LeadingMarginSpan

/**
 * Custom paragraph span that draws "N." in the leading margin of an ordered
 * list item. The [number] field is mutable so the renumber pass after edits
 * can update the displayed number in place — no remove/add cycle on the
 * editable's span list, no cursor jitter, no `TextWatcher` re-entry. Just
 * mutate and call `editText.invalidate()` to redraw.
 *
 * Apply with [android.text.Spanned.SPAN_PARAGRAPH] so the span snaps to
 * paragraph boundaries.
 */
class OrderedListSpan(
    var number: Int,
    private val gapPx: Int = DEFAULT_GAP_PX,
) : LeadingMarginSpan {

    override fun getLeadingMargin(first: Boolean): Int = gapPx

    override fun drawLeadingMargin(
        c: Canvas,
        p: Paint,
        x: Int,
        dir: Int,
        top: Int,
        baseline: Int,
        bottom: Int,
        text: CharSequence,
        start: Int,
        end: Int,
        first: Boolean,
        layout: Layout?,
    ) {
        if (!first) return
        val savedStyle = p.style
        p.style = Paint.Style.FILL
        c.drawText("$number.", x.toFloat(), baseline.toFloat(), p)
        p.style = savedStyle
    }

    companion object {
        const val DEFAULT_GAP_PX: Int = 48
    }
}
