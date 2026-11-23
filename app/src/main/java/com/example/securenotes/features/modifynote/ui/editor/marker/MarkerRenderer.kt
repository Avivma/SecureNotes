package com.example.securenotes.features.modifynote.ui.editor.marker

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.text.Editable
import android.text.Layout
import android.text.Spanned
import android.text.TextPaint
import android.text.style.AbsoluteSizeSpan
import android.text.style.ForegroundColorSpan
import android.text.style.LeadingMarginSpan
import android.text.style.LineHeightSpan
import com.example.securenotes.features.modifynote.ui.editor.span.TextLines

// ── Marker tag interface ────────────────────────────────────────────
//
// Every span applied by MarkerRenderer implements this so we can strip
// them all before re-rendering without touching overlay spans (Italic,
// Strikethrough, Color, H1, H2).

interface MarkerDerivedSpan

// ── Hide spans ──────────────────────────────────────────────────────
//
// Makes marker characters invisible without using ReplacementSpan (which
// breaks bidi/RTL layout). Uses tiny size + transparent color instead —
// the characters still occupy a negligible amount of space but remain
// in the text stream for bidi ordering.

class MarkerHideSizeSpan : AbsoluteSizeSpan(1, true), MarkerDerivedSpan

class MarkerHideColorSpan : ForegroundColorSpan(Color.TRANSPARENT), MarkerDerivedSpan

// ── Formatting spans that are marker-derived ────────────────────────

/**
 * A new list item holds only its hidden (1px) marker, so Android would make the
 * line 1px tall and squash the bullet and caret. List lines are kept at least as
 * tall as a line of normal text.
 */
abstract class FullHeightListLineSpan : LineHeightSpan.WithDensity, MarkerDerivedSpan {

    override fun chooseHeight(
        text: CharSequence,
        start: Int,
        end: Int,
        spanstartv: Int,
        lineHeight: Int,
        fm: Paint.FontMetricsInt,
    ) = Unit

    /** [paint] is the editor's base paint, i.e. normal text size. */
    override fun chooseHeight(
        text: CharSequence,
        start: Int,
        end: Int,
        spanstartv: Int,
        lineHeight: Int,
        fm: Paint.FontMetricsInt,
        paint: TextPaint,
    ) {
        val normal = paint.fontMetricsInt
        fm.top = minOf(fm.top, normal.top)
        fm.ascent = minOf(fm.ascent, normal.ascent)
        fm.descent = maxOf(fm.descent, normal.descent)
        fm.bottom = maxOf(fm.bottom, normal.bottom)
    }
}

class MarkerBulletSpan(
    private val gapPx: Int = DEFAULT_GAP_PX,
) : FullHeightListLineSpan(), LeadingMarginSpan {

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
        val bulletRadius = 4f * p.density
        val yCenter = (top + bottom) / 2f
        // dir is 1 for LTR, -1 for RTL. Position bullet in the leading margin.
        val bulletX = x + dir * gapPx / 2f
        c.drawCircle(bulletX, yCenter, bulletRadius, p)
        p.style = savedStyle
    }

    companion object {
        const val DEFAULT_GAP_PX: Int = 48
    }
}

class MarkerOrderedListSpan(
    val number: Int,
    private val gapPx: Int = DEFAULT_GAP_PX,
) : FullHeightListLineSpan(), LeadingMarginSpan {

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
        // dir is 1 for LTR, -1 for RTL. Position number in the leading margin.
        if (dir == -1) {
            // RTL: draw ".N" so it reads as "N." right-to-left
            val label = ".$number"
            val textWidth = p.measureText(label)
            c.drawText(label, x.toFloat() - textWidth, baseline.toFloat(), p)
        } else {
            val label = "$number."
            c.drawText(label, x.toFloat(), baseline.toFloat(), p)
        }
        p.style = savedStyle
    }

    companion object {
        const val DEFAULT_GAP_PX: Int = 48
    }
}

// Helper: Paint doesn't expose density directly, approximate from text size
private val Paint.density: Float
    get() = textSize / 14f // rough scaling factor

// ── Renderer ────────────────────────────────────────────────────────

/**
 * Applies visual spans to an [Editable] based on parsed [MarkerRegion]s.
 *
 * Workflow on every text change:
 * 1. [stripMarkerSpans] — remove all [MarkerDerivedSpan]s
 * 2. [MarkerParser.parse] — re-parse the text
 * 3. [render] — apply new marker-derived spans
 */
object MarkerRenderer {

    /**
     * Remove all marker-derived spans from the editable.
     */
    fun stripMarkerSpans(editable: Editable) {
        val spans = editable.getSpans(0, editable.length, MarkerDerivedSpan::class.java)
        for (span in spans) {
            editable.removeSpan(span)
        }
    }

    /**
     * Apply visual spans for each [MarkerRegion].
     * Call [stripMarkerSpans] first to avoid duplicates.
     */
    fun render(editable: Editable, regions: List<MarkerRegion>) {
        val len = editable.length
        for (region in regions) {
            when (region) {
                is MarkerRegion.BulletLine -> renderBullet(editable, region, len)
                is MarkerRegion.OrderedLine -> renderOrdered(editable, region, len)
            }
        }
    }

    /**
     * Convenience: strip + parse + render in one call.
     */
    fun rerender(editable: Editable) {
        stripMarkerSpans(editable)
        val regions = MarkerParser.parse(editable)
        render(editable, regions)
    }

    // ── Private renderers ───────────────────────────────────────────

    /**
     * Hide a range of marker characters by making them tiny + transparent.
     * Uses two spans so the characters stay in the text stream for bidi.
     */
    private fun hideRange(editable: Editable, start: Int, end: Int) {
        val flag = Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        editable.setSpan(MarkerHideSizeSpan(), start, end, flag)
        editable.setSpan(MarkerHideColorSpan(), start, end, flag)
    }

    private fun renderBullet(editable: Editable, region: MarkerRegion.BulletLine, len: Int) {
        val markerStart = region.lineStart
        val markerEnd = region.markerEnd.coerceAtMost(len)
        if (markerStart >= len || markerEnd > len) return

        // Hide "- " characters
        hideRange(editable, markerStart, markerEnd)

        // Apply bullet span to the paragraph (from marker start to line end)
        val lineEnd = TextLines.lineContentEnd(editable, markerStart)
        editable.setSpan(
            MarkerBulletSpan(),
            markerStart,
            lineEnd,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
    }

    private fun renderOrdered(editable: Editable, region: MarkerRegion.OrderedLine, len: Int) {
        val markerStart = region.lineStart
        val markerEnd = region.markerEnd.coerceAtMost(len)
        if (markerStart >= len || markerEnd > len) return

        // Hide "N. " characters
        hideRange(editable, markerStart, markerEnd)

        // Apply ordered list span to the paragraph
        val lineEnd = TextLines.lineContentEnd(editable, markerStart)
        editable.setSpan(
            MarkerOrderedListSpan(region.number),
            markerStart,
            lineEnd,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
    }
}
