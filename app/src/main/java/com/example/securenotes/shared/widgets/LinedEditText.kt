package com.example.securenotes.shared.widgets

import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import androidx.appcompat.widget.AppCompatEditText
import androidx.core.graphics.toColorInt
import kotlin.math.roundToInt

class LinedEditText(context: Context, attrs: AttributeSet?) : AppCompatEditText(context, attrs) {
    private val exactLineHeightPx = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_SP, 24f, resources.displayMetrics
    ).roundToInt()

    init {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
        includeFontPadding = false
        setLineSpacing(0f, 1f)
        lineHeight = exactLineHeightPx
        gravity = Gravity.TOP or Gravity.START
        background = LinesDrawable(exactLineHeightPx, resources.displayMetrics)
    }

    private class LinesDrawable(
        private val lineHeightPx: Int,
        displayMetrics: android.util.DisplayMetrics
    ) : Drawable() {
        private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = "#28283D".toColorInt() // Nocturne surfaceContainerHigh
            strokeWidth = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 1f, displayMetrics)
        }

        override fun draw(canvas: Canvas) {
            val b = bounds
            val count = b.height() / lineHeightPx
            var y = b.top + lineHeightPx.toFloat()
            val startX = b.left.toFloat()
            val stopX = b.right.toFloat()
            for (i in 0 until count) {
                canvas.drawLine(startX, y, stopX, y, linePaint)
                y += (lineHeightPx + 9.5f)
            }
        }

        override fun setAlpha(alpha: Int) {}
        override fun setColorFilter(colorFilter: ColorFilter?) {}
        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }
}
