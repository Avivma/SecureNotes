package com.example.securenotes.features.modifynote.ui.components

import android.content.Context
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatEditText

/**
 * AppCompatEditText subclass that exposes selection-change events via a public
 * callback. Required because [AppCompatEditText.onSelectionChanged] is `protected`
 * and cannot be observed from outside the class without subclassing.
 *
 * The Phase 3 toolbar will use this to highlight active formatting buttons
 * (bold/italic/etc.) based on what spans cover the cursor position.
 */
class FormatAwareEditText @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = androidx.appcompat.R.attr.editTextStyle,
) : AppCompatEditText(context, attrs, defStyleAttr) {

    /**
     * Invoked whenever the selection (cursor or selection range) changes.
     * Receives `(selStart, selEnd)`. Set this to observe selection changes.
     */
    var onSelectionChangedListener: ((Int, Int) -> Unit)? = null

    override fun onSelectionChanged(selStart: Int, selEnd: Int) {
        super.onSelectionChanged(selStart, selEnd)
        onSelectionChangedListener?.invoke(selStart, selEnd)
    }
}
