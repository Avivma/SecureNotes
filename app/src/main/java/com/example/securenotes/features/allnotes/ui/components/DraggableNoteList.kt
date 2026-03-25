package com.example.securenotes.features.allnotes.ui.components

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.securenotes.shared.ui.components.NoteCard
import com.example.securenotes.shared.ui.model.UiNote
import kotlin.math.roundToInt

private enum class DragSection { FAVORITES, REGULAR }

@Composable
fun DraggableNoteList(
    favoriteNotes: List<UiNote>,
    regularNotes: List<UiNote>,
    onReorderFavorites: (List<Int>) -> Unit,
    onReorderRegular: (List<Int>) -> Unit,
    onEditNote: (UiNote) -> Unit,
    onDeleteNote: (UiNote) -> Unit,
    onToggleFavorite: (UiNote) -> Unit,
) {
    val favItems = remember { favoriteNotes.toMutableStateList() }
    val regItems = remember { regularNotes.toMutableStateList() }

    var draggingSection by remember { mutableStateOf<DragSection?>(null) }
    var draggingId by remember { mutableStateOf<Int?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var itemHeightPx by remember { mutableFloatStateOf(1f) }

    // Sync from external state only when NOT dragging
    LaunchedEffect(favoriteNotes) {
        if (draggingId == null) {
            favItems.clear()
            favItems.addAll(favoriteNotes)
        }
    }
    LaunchedEffect(regularNotes) {
        if (draggingId == null) {
            regItems.clear()
            regItems.addAll(regularNotes)
        }
    }

    fun handleDragModifier(note: UiNote, section: DragSection): Modifier {
        val sectionItems = if (section == DragSection.FAVORITES) favItems else regItems
        return Modifier
            .pointerInput(note.id) {
                detectDragGestures(
                    onDragStart = {
                        draggingSection = section
                        draggingId = note.id
                        dragOffsetY = 0f
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        dragOffsetY += dragAmount.y
                        val currentIdx = sectionItems.indexOfFirst { it.id == draggingId }
                        if (currentIdx == -1) return@detectDragGestures
                        val targetIdx = (currentIdx + (dragOffsetY / itemHeightPx).roundToInt())
                            .coerceIn(0, sectionItems.size - 1)
                        if (targetIdx != currentIdx) {
                            val item = sectionItems.removeAt(currentIdx)
                            sectionItems.add(targetIdx, item)
                            dragOffsetY -= (targetIdx - currentIdx) * itemHeightPx
                        }
                    },
                    onDragEnd = {
                        if (section == DragSection.FAVORITES) {
                            onReorderFavorites(favItems.map { it.id })
                        } else {
                            onReorderRegular(regItems.map { it.id })
                        }
                        draggingId = null
                        draggingSection = null
                        dragOffsetY = 0f
                    },
                    onDragCancel = {
                        draggingId = null
                        draggingSection = null
                        dragOffsetY = 0f
                    },
                )
            }
    }

    LazyColumn(Modifier.fillMaxSize()) {
        if (favItems.isNotEmpty()) {
            item(key = "header_favorites") { SectionHeader("Favorites") }
            items(favItems, key = { "fav_${it.id}" }) { note ->
                val isDragging = draggingId == note.id
                Box(
                    modifier = Modifier
                        .zIndex(if (isDragging) 1f else 0f)
                        .graphicsLayer { translationY = if (isDragging) dragOffsetY else 0f }
                        .onSizeChanged { size -> if (size.height > 0) itemHeightPx = size.height.toFloat() }
                ) {
                    NoteCard(
                        note = note,
                        onClick = { if (draggingId == null) onEditNote(note) },
                        onDeleteClick = { onDeleteNote(note) },
                        onFavoriteClick = { onToggleFavorite(note) },
                        showDragHandle = true,
                        dragHandleModifier = handleDragModifier(note, DragSection.FAVORITES),
                    )
                }
            }
        }

        item(key = "header_all") { SectionHeader("All Notes") }
        items(regItems, key = { "reg_${it.id}" }) { note ->
            val isDragging = draggingId == note.id
            Box(
                modifier = Modifier
                    .zIndex(if (isDragging) 1f else 0f)
                    .graphicsLayer { translationY = if (isDragging) dragOffsetY else 0f }
                    .onSizeChanged { size -> if (size.height > 0) itemHeightPx = size.height.toFloat() }
            ) {
                NoteCard(
                    note = note,
                    onClick = { if (draggingId == null) onEditNote(note) },
                    onDeleteClick = { onDeleteNote(note) },
                    onFavoriteClick = { onToggleFavorite(note) },
                    showDragHandle = true,
                    dragHandleModifier = handleDragModifier(note, DragSection.REGULAR),
                )
            }
        }
    }
}
