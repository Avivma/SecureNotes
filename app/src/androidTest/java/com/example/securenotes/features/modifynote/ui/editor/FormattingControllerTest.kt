package com.example.securenotes.features.modifynote.ui.editor

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.securenotes.features.modifynote.ui.editor.direction.LineDirection
import com.example.securenotes.features.modifynote.ui.editor.model.EditorSnapshot
import com.example.securenotes.features.modifynote.ui.editor.model.FormatAction
import com.example.securenotes.features.modifynote.ui.editor.model.FormattingActiveState
import com.example.securenotes.features.modifynote.ui.editor.model.InlineStyle
import com.example.securenotes.features.modifynote.ui.editor.model.ListType
import com.example.securenotes.shared.data.richtext.SpanData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Drives the real controller with a real EditText, the way the screen does. */
@RunWith(AndroidJUnit4::class)
class FormattingControllerTest {

    private lateinit var editText: FormatAwareEditText
    private lateinit var controller: FormattingController
    private var lastSnapshot: EditorSnapshot? = null
    private var activeState = FormattingActiveState()

    @Before
    fun setUp() = onMain {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        editText = FormatAwareEditText(context)
        controller = FormattingController(
            editText = editText,
            onSnapshotCaptured = { snapshot, _ -> lastSnapshot = snapshot },
            onActiveStateChanged = { activeState = it },
        )
        controller.attach()
    }

    @Test
    fun selection_toggleBoldTwice_removesIt() = onMain {
        type("hello")
        editText.setSelection(0, 5)
        controller.perform(FormatAction.ToggleInline(InlineStyle.BOLD))
        assertTrue(activeState.isActive(InlineStyle.BOLD))
        assertEquals(listOf(SpanData.Bold(0, 5)), lastSnapshot?.spans)

        controller.perform(FormatAction.ToggleInline(InlineStyle.BOLD))
        assertFalse(activeState.isActive(InlineStyle.BOLD))
        assertEquals(emptyList<SpanData>(), lastSnapshot?.spans)
    }

    @Test
    fun caret_boldOnThenOff_affectsOnlyTheTypedLetters() = onMain {
        type("ab")
        controller.perform(FormatAction.ToggleInline(InlineStyle.BOLD))
        assertTrue(activeState.isActive(InlineStyle.BOLD))
        type("CD")
        controller.perform(FormatAction.ToggleInline(InlineStyle.BOLD))
        assertFalse(activeState.isActive(InlineStyle.BOLD))
        type("ef")

        assertEquals("abCDef", editText.text.toString())
        assertEquals(listOf(SpanData.Bold(2, 4)), lastSnapshot?.spans)
    }

    @Test
    fun caret_keyboardRewritingTheComposingWord_stylesOnlyNewLetters() = onMain {
        type("say ")
        controller.perform(FormatAction.ToggleInline(InlineStyle.ITALIC))
        // Keyboards with word suggestions replace the whole word on every key.
        composeWord(wordStart = 4, "h")
        composeWord(wordStart = 4, "hi")
        composeWord(wordStart = 4, "hit")

        assertEquals("say hit", editText.text.toString())
        assertEquals(listOf(SpanData.Italic(4, 7)), lastSnapshot?.spans)
    }

    @Test
    fun caret_movingTheCursor_dropsThePickedStyle() = onMain {
        type("abc")
        controller.perform(FormatAction.ToggleInline(InlineStyle.UNDERLINE))
        editText.setSelection(1)
        assertFalse(activeState.isActive(InlineStyle.UNDERLINE))
        type("x")
        assertEquals(emptyList<SpanData>(), lastSnapshot?.spans)
    }

    @Test
    fun caret_color_appliesToNextTyping() = onMain {
        type("a")
        controller.perform(FormatAction.SetColor(RED))
        type("b")
        assertEquals(RED, activeState.color)
        assertEquals(listOf(SpanData.Color(1, 2, RED)), lastSnapshot?.spans)
    }

    @Test
    fun caret_colorChangeInsideAComposingWord_keepsEachColor() = onMain {
        controller.perform(FormatAction.SetColor(GREEN))
        listOf("g", "gg", "ggg", "gggg").forEach { composeWord(wordStart = 0, it) }
        controller.perform(FormatAction.SetColor(ORANGE))
        listOf("ggggo", "ggggoo", "ggggooo").forEach { composeWord(wordStart = 0, it) }

        assertEquals(
            listOf(SpanData.Color(0, 4, GREEN), SpanData.Color(4, 7, ORANGE)),
            lastSnapshot?.spans,
        )
        assertEquals(ORANGE, activeState.color)
    }

    @Test
    fun caret_boldOffInsideAComposingWord_keepsEarlierLettersBold() = onMain {
        controller.perform(FormatAction.ToggleInline(InlineStyle.BOLD))
        listOf("a", "ab").forEach { composeWord(wordStart = 0, it) }
        controller.perform(FormatAction.ToggleInline(InlineStyle.BOLD))
        listOf("abc", "abcd").forEach { composeWord(wordStart = 0, it) }

        assertEquals(listOf(SpanData.Bold(0, 2)), lastSnapshot?.spans)
    }

    @Test
    fun composing_withoutPicks_keepsExistingFormatting() = onMain {
        type("hi ")
        editText.setSelection(0, 2)
        controller.perform(FormatAction.ToggleInline(InlineStyle.UNDERLINE))
        editText.setSelection(3)
        listOf("y", "yo").forEach { composeWord(wordStart = 3, it) }

        assertEquals(listOf(SpanData.Underline(0, 2)), lastSnapshot?.spans)
    }

    @Test
    fun caret_strikethroughOnThenOff_keepsThePickedColor() = onMain {
        controller.perform(FormatAction.SetColor(GREEN))
        controller.perform(FormatAction.ToggleInline(InlineStyle.STRIKETHROUGH))
        type("ab")
        controller.perform(FormatAction.ToggleInline(InlineStyle.STRIKETHROUGH))
        type("cd")

        assertEquals(GREEN, activeState.color)
        assertEquals(listOf(SpanData.Strike(0, 2), SpanData.Color(0, 4, GREEN)), lastSnapshot?.spans)
    }

    @Test
    fun clearFormatting_onSelection_keepsColor() = onMain {
        type("hello")
        editText.setSelection(0, 5)
        controller.perform(FormatAction.SetColor(GREEN))
        controller.perform(FormatAction.ToggleInline(InlineStyle.BOLD))
        controller.perform(FormatAction.ClearFormatting)
        assertEquals(listOf(SpanData.Color(0, 5, GREEN)), lastSnapshot?.spans)
    }

    @Test
    fun enterAfterHebrew_keepsTheNewLineRtl_untilEnglishIsTyped() = onMain {
        type("שלום\n")
        assertEquals("שלום\n$RLM", editText.text.toString())
        assertEquals(6, editText.selectionStart)

        type("abc")
        assertEquals("שלום\nabc", editText.text.toString())
    }

    @Test
    fun backspaceOnEmptyRtlLine_removesTheLine() = onMain {
        type("שלום\n")
        editText.text!!.delete(5, 6)
        assertEquals("שלום", editText.text.toString())
        assertEquals(4, editText.selectionStart)
    }

    @Test
    fun erasingTheLettersOfAnRtlLine_keepsItRtl() = onMain {
        type("שלום\n")
        val emptyLine = editText.text.toString()
        type("אב")
        backspace(2)
        assertEquals(emptyLine, editText.text.toString())
        assertEquals(emptyLine.length, editText.selectionStart)
    }

    @Test
    fun erasingTheLettersOfAnRtlListItem_keepsItRtl() = onMain {
        type("שלום")
        controller.perform(FormatAction.ToggleList(ListType.BULLET))
        type("\n")
        val emptyItem = editText.text.toString()
        assertEquals(RLM, emptyItem.last())
        type("אב")
        backspace(2)
        assertEquals(emptyItem, editText.text.toString())
        assertEquals(emptyItem.length, editText.selectionStart)
    }

    @Test
    fun erasingTheLettersOfAnEnglishLine_addsNoMark() = onMain {
        type("ab")
        backspace(2)
        assertEquals("", editText.text.toString())
    }

    @Test
    fun snapshot_roundTrip_keepsFormatting() = onMain {
        type("bold")
        editText.setSelection(0, 4)
        controller.perform(FormatAction.ToggleInline(InlineStyle.BOLD))
        val saved = controller.captureSnapshot()

        controller.applySnapshot(EditorSnapshot(text = "", spans = emptyList()))
        controller.applySnapshot(saved)
        assertEquals(listOf(SpanData.Bold(0, 4)), controller.captureSnapshot().spans)
    }

    /** Types at the caret, one character per edit, like a keyboard without suggestions. */
    private fun type(chars: String) {
        chars.forEach { c ->
            val caret = editText.selectionStart.coerceAtLeast(0)
            editText.text!!.insert(caret, c.toString())
        }
    }

    /** Deletes [count] characters before the caret, one per edit. */
    private fun backspace(count: Int) {
        repeat(count) {
            val caret = editText.selectionStart
            editText.text!!.delete(caret - 1, caret)
        }
    }

    /** Replaces the word starting at [wordStart] with [word], the way a composing keyboard does. */
    private fun composeWord(wordStart: Int, word: String) {
        val text = editText.text!!
        text.replace(wordStart, text.length, word)
        editText.setSelection(text.length)
    }

    /** Views must be touched on the main thread; failures are rethrown here so the test reports them. */
    private fun onMain(block: () -> Unit) {
        var failure: Throwable? = null
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            try {
                block()
            } catch (t: Throwable) {
                failure = t
            }
        }
        failure?.let { throw it }
    }

    private companion object {
        const val RED = 0xFFFF0000.toInt()
        const val GREEN = 0xFF51CF66.toInt()
        const val ORANGE = 0xFFFFA94D.toInt()
        const val RLM = LineDirection.RTL_MARK
    }
}
