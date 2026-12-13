package com.example.securenotes.features.modifynote.ui.components

import com.example.securenotes.features.modifynote.ui.editor.FormatAwareEditText
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup

import android.widget.EditText
import android.widget.ScrollView
import androidx.appcompat.widget.AppCompatEditText
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import android.view.inputmethod.InputMethodManager
import kotlinx.coroutines.delay
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.widget.addTextChangedListener
import com.example.securenotes.features.modifynote.ui.editor.fold.FoldFrame
import com.example.securenotes.features.modifynote.ui.editor.fold.FoldHeader
import com.example.securenotes.features.modifynote.ui.editor.recording.RecordingOverlayLayout
import com.example.securenotes.features.modifynote.ui.utils.ModifyNoteViewsManager.ViewData
import com.example.securenotes.shared.ui.theme.Nocturne

private val onSurfaceArgb = android.graphics.Color.rgb(0xE2, 0xE0, 0xFC) // Nocturne.onSurface
private val onSurface90Argb = android.graphics.Color.argb(0xE6, 0xE2, 0xE0, 0xFC) // 90% opacity
private val hintArgb = android.graphics.Color.argb(0x66, 0xC9, 0xC4, 0xD5) // Nocturne.onSurfaceVariant 40%
private val contentBgColor = Color(0xFF16162B) // gentle tint over Nocturne.surface

/**
 * The text stands this far inside the section, at both sides. The room is for
 * the card of a folded part, which is wider than the text.
 */
private val textSide = FoldFrame.SIDE_DP.dp

/**
 * After undo/redo, place the cursor at the point of change rather than
 * keeping it at the stale position.  Scans from the start to find where
 * the two strings diverge; if the new text is longer the cursor lands
 * after the re-inserted characters, otherwise right at the deletion point.
 */
private fun cursorAfterChange(oldText: String, newText: String): Int {
    val minLen = minOf(oldText.length, newText.length)
    var i = 0
    while (i < minLen && oldText[i] == newText[i]) i++
    return if (newText.length > oldText.length) i + (newText.length - oldText.length) else i
}

/**
 * Note editor section: title + content fields.
 *
 * **Title** is still a plain `AppCompatEditText` with an inline text watcher
 * and the diff-based cursor restore (`cursorAfterChange`) for undo/redo.
 *
 * **Content** is a [FormatAwareEditText]. It is NOT wired here — the parent
 * screen owns a [com.example.securenotes.features.modifynote.ui.editor.FormattingController]
 * which it attaches to the EditText via [onContentEditTextReady]. The
 * controller installs its own `TextWatcher` and handles snapshot capture +
 * apply. We just create the view and report it.
 */
@Composable
fun NoteEditorSection(
    modifier: Modifier = Modifier,
    viewData: ViewData,
    onTitleChanged: (String) -> Unit,
    onTitleFocused: () -> Unit,
    onContentFocused: () -> Unit,
    onTitleEditTextReady: (EditText) -> Unit,
    onContentEditTextReady: (FormatAwareEditText) -> Unit,
    /** The item of a recording placed in the text, by the recording's uuid. */
    recordingItem: @Composable (uuid: String) -> Unit = {},
    /** The line of that recording has to be this tall, in pixels. */
    onRecordingItemHeight: (uuid: String, heightPx: Int) -> Unit = { _, _ -> },
    /** A note that is being made now: the cursor starts in the title and the keyboard comes up. */
    isNewNote: Boolean = false,
    /** The short line of a folded part, with its arrow and its menu. */
    foldItem: @Composable (FoldHeader) -> Unit = {},
    /** The header line of the fold with this short line has to be this tall, in pixels. */
    onFoldItemHeight: (title: String, heightPx: Int) -> Unit = { _, _ -> },
) {
    val titleFromVm by viewData.title.observeAsState("")
    // The views below are made once; they reach what is current through these.
    val currentRecordingItem by rememberUpdatedState(recordingItem)
    val currentOnRecordingItemHeight by rememberUpdatedState(onRecordingItemHeight)
    val currentFoldItem by rememberUpdatedState(foldItem)
    val currentOnFoldItemHeight by rememberUpdatedState(onFoldItemHeight)

    var suppressTitleUpdate by remember { mutableStateOf(false) }

    val titleViewRef = remember { mutableStateOf<AppCompatEditText?>(null) }

    LaunchedEffect(titleFromVm) {
        val view = titleViewRef.value ?: return@LaunchedEffect
        val oldText = view.text.toString()
        if (oldText != titleFromVm) {
            suppressTitleUpdate = true
            view.setText(titleFromVm)
            view.setSelection(cursorAfterChange(oldText, titleFromVm))
            suppressTitleUpdate = false
        }
    }

    // Once each time a new note is opened.
    var isTitleFocusAsked by remember { mutableStateOf(false) }
    LaunchedEffect(isNewNote, titleViewRef.value) {
        val view = titleViewRef.value ?: return@LaunchedEffect
        if (!isNewNote || isTitleFocusAsked) return@LaunchedEffect
        // After the screen has slid in; the keyboard is not given to a view that is not shown yet.
        delay(200)
        view.requestFocus()
        view.context.getSystemService(InputMethodManager::class.java)
            ?.showSoftInput(view, InputMethodManager.SHOW_IMPLICIT)
        isTitleFocusAsked = true
    }

    Column(modifier = modifier) {
        // Title field — large, bold
        AndroidView(
            modifier = Modifier.fillMaxWidth().padding(horizontal = textSide),
            factory = { ctx ->
                AppCompatEditText(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                    )
                    hint = "Enter title..."
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 28f)
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(onSurfaceArgb)
                    setHintTextColor(hintArgb)
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    setSingleLine(false)
                    maxLines = 3
                    textDirection = android.view.View.TEXT_DIRECTION_ANY_RTL

                    addTextChangedListener { editable ->
                        if (!suppressTitleUpdate) {
                            onTitleChanged(editable?.toString() ?: "")
                        }
                    }
                    setOnFocusChangeListener { _, hasFocus ->
                        if (hasFocus) onTitleFocused()
                    }
                    titleViewRef.value = this
                    onTitleEditTextReady(this)
                }
            },
            update = {},
        )

        Spacer(Modifier.height(8.dp))

        // Content field (FormatAwareEditText inside ScrollView for proper scroll buffer).
        // The FormattingController owned by the parent screen attaches its own
        // TextWatcher; we do NOT install one here.
        AndroidView(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clipToBounds()
                // The tint lies under the text only; a fold's card reaches past it at both sides.
                .drawBehind {
                    val side = textSide.toPx()
                    drawRect(contentBgColor, topLeft = Offset(side, 0f), size = Size(size.width - 2 * side, size.height))
                },
            factory = { ctx ->
                val density = ctx.resources.displayMetrics.density
                val bottomPaddingPx = (160 * density).toInt() // static scroll buffer
                val sidePaddingPx = (FoldFrame.SIDE_DP * density).toInt()

                val editText = FormatAwareEditText(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                    )
                    hint = "Start writing..."
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                    setTextColor(onSurface90Argb)
                    setHintTextColor(hintArgb)
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    gravity = Gravity.TOP or Gravity.START
                    textDirection = android.view.View.TEXT_DIRECTION_ANY_RTL
                    setPadding(paddingLeft + sidePaddingPx, paddingTop, paddingRight + sidePaddingPx, bottomPaddingPx)

                    setOnFocusChangeListener { _, hasFocus ->
                        if (hasFocus) onContentFocused()
                    }
                    onContentEditTextReady(this)
                }

                ScrollView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    isFillViewport = true
                    isVerticalScrollBarEnabled = false
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    // The text box, and over it the items of the recordings placed in the text.
                    addView(
                        RecordingOverlayLayout(
                            context = ctx,
                            editText = editText,
                            item = { uuid -> currentRecordingItem(uuid) },
                            onItemHeight = { uuid, heightPx -> currentOnRecordingItemHeight(uuid, heightPx) },
                            foldItem = { header -> currentFoldItem(header) },
                            onFoldItemHeight = { title, heightPx -> currentOnFoldItemHeight(title, heightPx) },
                            foldCardColor = Nocturne.surfaceContainerHigh.toArgb(),
                            foldPanelColor = contentBgColor.toArgb(),
                        ),
                        ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT),
                    )
                }
            },
            update = {},
        )
    }
}
