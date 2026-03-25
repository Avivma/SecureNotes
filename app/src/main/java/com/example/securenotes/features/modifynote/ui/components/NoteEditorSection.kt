package com.example.securenotes.features.modifynote.ui.components

import android.graphics.Typeface
import android.util.TypedValue
import android.view.ViewGroup
import android.widget.EditText
import androidx.appcompat.widget.AppCompatEditText
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Divider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.widget.addTextChangedListener
import android.graphics.Color as AndroidColor
import com.example.securenotes.features.modifynote.ui.utils.ModifyNoteViewsManager.ViewData
import com.example.securenotes.shared.widgets.LinedEditText

@Composable
fun NoteEditorSection(
    modifier: Modifier = Modifier,
    viewData: ViewData,
    onTitleChanged: (String) -> Unit,
    onContentChanged: (String) -> Unit,
    onTitleFocused: () -> Unit,
    onContentFocused: () -> Unit,
    onTitleEditTextReady: (EditText) -> Unit,
    onContentEditTextReady: (EditText) -> Unit,
) {
    val titleFromVm by viewData.title.observeAsState("")
    val contentFromVm by viewData.content.observeAsState("")

    // Track whether a text change came from the ViewModel (undo/redo or initial load),
    // so we can avoid sending it back as a "user typed" event.
    var suppressTitleUpdate by remember { mutableStateOf(false) }
    var suppressContentUpdate by remember { mutableStateOf(false) }

    val titleViewRef = remember { mutableStateOf<AppCompatEditText?>(null) }
    val contentViewRef = remember { mutableStateOf<LinedEditText?>(null) }

    // Push ViewModel-side changes into the AndroidViews (undo/redo, initial load)
    LaunchedEffect(titleFromVm) {
        val view = titleViewRef.value ?: return@LaunchedEffect
        if (view.text.toString() != titleFromVm) {
            suppressTitleUpdate = true
            view.setText(titleFromVm)
            view.setSelection(titleFromVm.length.coerceAtMost(view.text?.length ?: 0))
            suppressTitleUpdate = false
        }
    }

    LaunchedEffect(contentFromVm) {
        val view = contentViewRef.value ?: return@LaunchedEffect
        if (view.text.toString() != contentFromVm) {
            suppressContentUpdate = true
            view.setText(contentFromVm)
            view.setSelection(contentFromVm.length.coerceAtMost(view.text?.length ?: 0))
            suppressContentUpdate = false
        }
    }

    Column(modifier = modifier) {
        // Title field
        AndroidView(
            modifier = Modifier.fillMaxWidth(),
            factory = { ctx ->
                AppCompatEditText(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                    )
                    hint = "Title"
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(AndroidColor.WHITE)
                    setHintTextColor(0x88FFFFFF.toInt())
                    setBackgroundColor(AndroidColor.TRANSPARENT)
                    setSingleLine(false)
                    maxLines = 3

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

        Divider(
            thickness = 1.dp,
            color = Color.White.copy(alpha = 0.3f),
        )

        // Content field (LinedEditText)
        AndroidView(
            modifier = Modifier.fillMaxWidth().weight(1f),
            factory = { ctx ->
                LinedEditText(ctx, null).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    hint = "Note content..."
                    setTextColor(AndroidColor.WHITE)
                    setHintTextColor(0x88FFFFFF.toInt())

                    addTextChangedListener { editable ->
                        if (!suppressContentUpdate) {
                            onContentChanged(editable?.toString() ?: "")
                        }
                    }
                    setOnFocusChangeListener { _, hasFocus ->
                        if (hasFocus) onContentFocused()
                    }
                    contentViewRef.value = this
                    onContentEditTextReady(this)
                }
            },
            update = {},
        )
    }
}
