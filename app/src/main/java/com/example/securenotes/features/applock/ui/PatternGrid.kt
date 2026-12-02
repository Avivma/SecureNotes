package com.example.securenotes.features.applock.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.securenotes.features.applock.domain.Pattern
import com.example.securenotes.shared.ui.theme.Nocturne
import kotlin.math.hypot

/**
 * Three by three dots on which a pattern is drawn with one stroke of the finger.
 *
 * A dot is taken when the finger comes near it. A dot that lies exactly between
 * the last one and the new one is taken on the way, as on the phone's own lock.
 * [onDrawn] is called when the finger is lifted.
 *
 * @param shown a pattern to show instead of the one being drawn (a wrong one, for a moment).
 */
@Composable
fun PatternGrid(
    onDrawn: (Pattern) -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Nocturne.primary,
    isEnabled: Boolean = true,
    shown: Pattern? = null,
) {
    var drawing by remember { mutableStateOf<Pattern>(emptyList()) }
    var finger by remember { mutableStateOf<Offset?>(null) }
    val currentOnDrawn by rememberUpdatedState(onDrawn)
    val haptics = LocalHapticFeedback.current
    val dots = shown ?: drawing

    Canvas(
        modifier = modifier
            .size(GRID)
            .alpha(if (isEnabled) 1f else 0.35f)
            .semantics { contentDescription = "Pattern grid, three by three dots" }
            .pointerInput(isEnabled) {
                if (!isEnabled) return@pointerInput
                val cell = size.width / 3f
                fun center(dot: Int) = Offset(cell * (dot % 3 + 0.5f), cell * (dot / 3 + 0.5f))
                fun dotAt(at: Offset): Int? = (0 until 9).firstOrNull { dot ->
                    val c = center(dot)
                    hypot(at.x - c.x, at.y - c.y) <= cell * HIT_PART
                }
                fun take(at: Offset) {
                    val dot = dotAt(at) ?: return
                    if (dot in drawing) return
                    val added = buildList {
                        drawing.lastOrNull()?.let { last -> between(last, dot)?.takeIf { it !in drawing }?.let(::add) }
                        add(dot)
                    }
                    drawing = drawing + added
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                awaitEachGesture {
                    val down = awaitFirstDown()
                    drawing = emptyList()
                    finger = down.position
                    take(down.position)
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        finger = change.position
                        take(change.position)
                        change.consume()
                    }
                    finger = null
                    val done = drawing
                    drawing = emptyList()
                    if (done.isNotEmpty()) currentOnDrawn(done)
                }
            },
    ) {
        val cell = size.width / 3f
        fun center(dot: Int) = Offset(cell * (dot % 3 + 0.5f), cell * (dot / 3 + 0.5f))
        val line = 6.dp.toPx()
        dots.zipWithNext { a, b ->
            drawLine(color.copy(alpha = 0.55f), center(a), center(b), strokeWidth = line, cap = StrokeCap.Round)
        }
        val tip = finger
        if (shown == null && tip != null && dots.isNotEmpty()) {
            drawLine(color.copy(alpha = 0.55f), center(dots.last()), tip, strokeWidth = line, cap = StrokeCap.Round)
        }
        for (dot in 0 until 9) {
            if (dot in dots) {
                drawCircle(color.copy(alpha = 0.18f), radius = 22.dp.toPx(), center = center(dot))
                drawCircle(color, radius = 10.dp.toPx(), center = center(dot))
            } else {
                drawCircle(Nocturne.outline, radius = 7.dp.toPx(), center = center(dot))
            }
        }
    }
}

/** The dot exactly half way between two dots, if there is one. */
private fun between(a: Int, b: Int): Int? {
    val rows = a / 3 + b / 3
    val columns = a % 3 + b % 3
    return if (rows % 2 == 0 && columns % 2 == 0) (rows / 2) * 3 + columns / 2 else null
}

private val GRID = 264.dp

/** How near a dot the finger has to come, as a part of the distance between dots. */
private const val HIT_PART = 0.3f

@Preview(showBackground = true, backgroundColor = 0xFF111125)
@Composable
private fun PatternGridPreview() {
    PatternGrid(onDrawn = {}, shown = listOf(0, 3, 6, 7, 8))
}
