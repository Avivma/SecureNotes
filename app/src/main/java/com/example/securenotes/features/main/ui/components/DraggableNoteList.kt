package com.example.securenotes.features.main.ui.components

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.zIndex
import com.example.securenotes.features.main.ui.model.UiNote
import kotlin.math.roundToInt

@Composable
fun DraggableNoteList(
    notes: List<UiNote>,
    onReorder: (List<Int>) -> Unit,
    onEditNote: (UiNote) -> Unit,
    onDeleteNote: (UiNote) -> Unit,
) {
    val items = remember(notes) { notes.toMutableStateList() }
    var draggingId by remember { mutableStateOf<Int?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var itemHeightPx by remember { mutableFloatStateOf(1f) }

    LazyColumn(Modifier.fillMaxSize()) {
        items(items, key = { it.id }) { note ->
            val isDragging = draggingId == note.id
            Box(
                Modifier
                    .zIndex(if (isDragging) 1f else 0f)
                    .graphicsLayer { translationY = if (isDragging) dragOffsetY else 0f }
                    .onSizeChanged { size -> if (size.height > 0) itemHeightPx = size.height.toFloat() }
                    .pointerInput(note.id) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                draggingId = note.id
                                dragOffsetY = 0f
                            },
                            onDrag = { change, delta ->
                                change.consume()
                                dragOffsetY += delta.y
                                val currentIdx = items.indexOfFirst { it.id == draggingId }
                                if (currentIdx == -1) return@detectDragGesturesAfterLongPress
                                val targetIdx = (currentIdx + (dragOffsetY / itemHeightPx).roundToInt())
                                    .coerceIn(0, items.size - 1)
                                if (targetIdx != currentIdx) {
                                    val item = items.removeAt(currentIdx)
                                    items.add(targetIdx, item)
                                    dragOffsetY -= (targetIdx - currentIdx) * itemHeightPx
                                }
                            },
                            onDragEnd = {
                                draggingId = null
                                dragOffsetY = 0f
                                onReorder(items.map { it.id })
                            },
                            onDragCancel = {
                                draggingId = null
                                dragOffsetY = 0f
                            },
                        )
                    }
            ) {
                NoteCard(
                    note = note,
                    onClick = { if (draggingId == null) onEditNote(note) },
                    onDeleteClick = { onDeleteNote(note) },
                )
            }
        }
    }
}
