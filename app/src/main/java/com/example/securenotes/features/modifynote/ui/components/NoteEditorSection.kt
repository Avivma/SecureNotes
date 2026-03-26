package com.example.securenotes.features.modifynote.ui.components

import android.graphics.Typeface
import android.util.TypedValue
import android.view.ViewGroup
import android.widget.EditText
import androidx.appcompat.widget.AppCompatEditText
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.widget.addTextChangedListener
import com.example.securenotes.features.modifynote.ui.utils.ModifyNoteViewsManager.ViewData
import com.example.securenotes.shared.ui.theme.Nocturne
import com.example.securenotes.shared.widgets.LinedEditText

private val onSurfaceArgb = android.graphics.Color.rgb(0xE2, 0xE0, 0xFC) // Nocturne.onSurface
private val onSurface90Argb = android.graphics.Color.argb(0xE6, 0xE2, 0xE0, 0xFC) // 90% opacity
private val hintArgb = android.graphics.Color.argb(0x66, 0xC9, 0xC4, 0xD5) // Nocturne.onSurfaceVariant 40%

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

    var suppressTitleUpdate by remember { mutableStateOf(false) }
    var suppressContentUpdate by remember { mutableStateOf(false) }

    val titleViewRef = remember { mutableStateOf<AppCompatEditText?>(null) }
    val contentViewRef = remember { mutableStateOf<LinedEditText?>(null) }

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
        // Title field — large, bold
        AndroidView(
            modifier = Modifier.fillMaxWidth(),
            factory = { ctx ->
                AppCompatEditText(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                    )
                    hint = "Enter note title..."
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 28f)
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(onSurfaceArgb)
                    setHintTextColor(hintArgb)
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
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

        Spacer(Modifier.height(16.dp))

        // Content field
        AndroidView(
            modifier = Modifier.fillMaxWidth().weight(1f),
            factory = { ctx ->
                LinedEditText(ctx, null).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    hint = "Start writing..."
                    setTextColor(onSurface90Argb)
                    setHintTextColor(hintArgb)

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
