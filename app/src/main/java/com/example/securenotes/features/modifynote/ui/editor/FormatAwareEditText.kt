package com.example.securenotes.features.modifynote.ui.editor

import android.content.Context
import android.util.AttributeSet
import android.view.KeyEvent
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

    /**
     * Asked when Back is pressed while the keyboard is up, before the keyboard
     * gets it. Returning `true` means Back was used up and the keyboard stays.
     */
    var onBackBeforeKeyboard: (() -> Boolean)? = null

    override fun onKeyPreIme(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP &&
            onBackBeforeKeyboard?.invoke() == true
        ) {
            return true
        }
        // The press that goes with a used-up release is swallowed too, or the keyboard would close on it.
        if (keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_DOWN && isBackWanted()) return true
        return super.onKeyPreIme(keyCode, event)
    }

    /** Whether [onBackBeforeKeyboard] would use Back up; asked on the press, acted on at the release. */
    var isBackWanted: () -> Boolean = { false }

    override fun onSelectionChanged(selStart: Int, selEnd: Int) {
        super.onSelectionChanged(selStart, selEnd)
        onSelectionChangedListener?.invoke(selStart, selEnd)
    }
}
