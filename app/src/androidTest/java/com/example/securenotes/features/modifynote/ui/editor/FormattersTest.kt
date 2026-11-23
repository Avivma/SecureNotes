package com.example.securenotes.features.modifynote.ui.editor

import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.StaticLayout
import android.text.TextPaint
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.securenotes.features.modifynote.ui.editor.direction.LineDirection
import com.example.securenotes.features.modifynote.ui.editor.format.HeadingFormatter
import com.example.securenotes.features.modifynote.ui.editor.format.InlineFormatter
import com.example.securenotes.features.modifynote.ui.editor.format.ListFormatter
import com.example.securenotes.features.modifynote.ui.editor.marker.MarkerRenderer
import com.example.securenotes.features.modifynote.ui.editor.model.CharFormat
import com.example.securenotes.features.modifynote.ui.editor.model.HeadingLevel
import com.example.securenotes.features.modifynote.ui.editor.model.InlineStyle
import com.example.securenotes.features.modifynote.ui.editor.model.ListType
import com.example.securenotes.features.modifynote.ui.editor.span.SpanCodec
import com.example.securenotes.features.modifynote.ui.editor.span.TextChange
import com.example.securenotes.shared.data.richtext.SpanData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The formatters only work on text, so they are tested without any screen. */
@RunWith(AndroidJUnit4::class)
class FormattersTest {

    @Test
    fun toggleOnSelection_turnsOnThenOff() {
        val text = SpannableStringBuilder("hello world")
        InlineFormatter.toggle(text, 0, 5, InlineStyle.BOLD)
        assertTrue(InlineFormatter.isActive(text, 0, 5, InlineStyle.BOLD))

        InlineFormatter.toggle(text, 0, 5, InlineStyle.BOLD)
        assertFalse(InlineFormatter.isActive(text, 0, 5, InlineStyle.BOLD))
        assertEquals(emptyList<SpanData>(), SpanCodec.extract(text))
    }

    @Test
    fun removingPartOfAStyle_keepsTheRest() {
        val text = SpannableStringBuilder("0123456789")
        InlineFormatter.toggle(text, 2, 8, InlineStyle.ITALIC)
        InlineFormatter.toggle(text, 4, 6, InlineStyle.ITALIC)
        assertEquals(
            listOf(SpanData.Italic(2, 4), SpanData.Italic(6, 8)),
            SpanCodec.extract(text),
        )
    }

    @Test
    fun addingNextToAStyle_mergesIntoOneSpan() {
        val text = SpannableStringBuilder("0123456789")
        InlineFormatter.toggle(text, 0, 3, InlineStyle.UNDERLINE)
        InlineFormatter.toggle(text, 3, 6, InlineStyle.UNDERLINE)
        assertEquals(listOf(SpanData.Underline(0, 6)), SpanCodec.extract(text))
    }

    @Test
    fun color_setAndCleared() {
        val text = SpannableStringBuilder("hello")
        InlineFormatter.setColor(text, 0, 5, 0xFFFF0000.toInt())
        assertEquals(0xFFFF0000.toInt(), InlineFormatter.colorAt(text, 0, 5))
        InlineFormatter.setColor(text, 0, 5, null)
        assertNull(InlineFormatter.colorAt(text, 0, 5))
    }

    @Test
    fun heading_isSavedOnlyAsHeading_andRemovedCleanly() {
        val text = SpannableStringBuilder("Title\nbody")
        HeadingFormatter.set(text, 0, 0, HeadingLevel.H1)
        assertEquals(HeadingLevel.H1, HeadingFormatter.levelAt(text, 2))
        // The heading's own bold must not be saved as separate user bold.
        assertEquals(listOf(SpanData.H1(0, 6)), SpanCodec.extract(text))
        assertFalse(InlineFormatter.isActive(text, 0, 5, InlineStyle.BOLD))

        HeadingFormatter.set(text, 0, 0, null)
        assertNull(HeadingFormatter.levelAt(text, 2))
        assertEquals(emptyList<SpanData>(), SpanCodec.extract(text))
    }

    @Test
    fun heading_onEmptyLastLine_coversTextTypedThere() {
        val text = SpannableStringBuilder("intro\n")
        HeadingFormatter.set(text, 6, 6, HeadingLevel.H2)
        text.append("Big title")
        assertEquals(HeadingLevel.H2, HeadingFormatter.levelAt(text, 8))
    }

    @Test
    fun headingShortcut_convertsHashSpace() {
        val text = SpannableStringBuilder("# ")
        assertTrue(HeadingFormatter.applyShortcut(text, 1))
        assertEquals("", text.toString())
    }

    @Test
    fun bulletList_onEmptyNote_toggles() {
        val text = SpannableStringBuilder("")
        ListFormatter.toggle(text, 0, 0, ListType.BULLET)
        assertEquals("- ", text.toString())
        assertEquals(ListType.BULLET, ListFormatter.typeAt(text, 0))

        ListFormatter.toggle(text, 0, 0, ListType.BULLET)
        assertEquals("", text.toString())
    }

    @Test
    fun numberedList_numbersEveryLine_andReplacesBullets() {
        val text = SpannableStringBuilder("- a\nb\nc")
        ListFormatter.toggle(text, 0, text.length, ListType.ORDERED)
        assertEquals("1. a\n2. b\n3. c", text.toString())
    }

    @Test
    fun numberedList_continuesNumberingFromLineAbove() {
        val text = SpannableStringBuilder("1. a\n2. b\nc")
        ListFormatter.toggle(text, 10, 10, ListType.ORDERED)
        assertEquals("1. a\n2. b\n3. c", text.toString())
    }

    @Test
    fun enter_continuesList_andEnterOnEmptyItemEndsIt() {
        val text = SpannableStringBuilder("1. first\n")
        assertEquals(12, ListFormatter.onNewline(text, 8))
        assertEquals("1. first\n2. ", text.toString())

        text.append("\n")
        assertEquals(9, ListFormatter.onNewline(text, 12))
        assertEquals("1. first\n", text.toString())
    }

    @Test
    fun enter_onPlainLine_doesNothing() {
        val text = SpannableStringBuilder("plain\n")
        assertNull(ListFormatter.onNewline(text, 5))
    }

    @Test
    fun textChange_findsOnlyTheTypedLetter_whenKeyboardRewritesTheWord() {
        val change = TextChange.of(replaced = "hel", newText = "say hell", start = 4, newLength = 4)
        assertEquals(3, change.keptPrefix)
        assertEquals(7, change.insertedStart)
        assertEquals(8, change.insertedEnd)
    }

    @Test
    fun textChange_hasNoInsertionForDeletion() {
        assertFalse(TextChange.of(replaced = "x", newText = "ab", start = 1, newLength = 0).hasInsertion)
    }

    @Test
    fun formatsOf_readsEachCharacter() {
        val text = SpannableStringBuilder("abcd")
        InlineFormatter.toggle(text, 1, 3, InlineStyle.BOLD)
        InlineFormatter.setColor(text, 2, 4, 0xFF00FF00.toInt())
        val formats = InlineFormatter.formatsOf(text, 0, 4)
        assertEquals(CharFormat.PLAIN, formats[0])
        assertEquals(CharFormat(setOf(InlineStyle.BOLD)), formats[1])
        assertEquals(CharFormat(setOf(InlineStyle.BOLD), 0xFF00FF00.toInt()), formats[2])
        assertEquals(CharFormat(color = 0xFF00FF00.toInt()), formats[3])
    }

    @Test
    fun clear_removesStylesButKeepsColor() {
        val text = SpannableStringBuilder("hello")
        InlineFormatter.setColor(text, 0, 5, GREEN)
        InlineFormatter.toggle(text, 0, 5, InlineStyle.BOLD)
        InlineFormatter.toggle(text, 0, 5, InlineStyle.STRIKETHROUGH)
        InlineFormatter.clear(text, 0, 5)
        assertEquals(listOf(SpanData.Color(0, 5, GREEN)), SpanCodec.extract(text))
    }

    @Test
    fun strikethroughOnAndOff_keepsColor() {
        val text = SpannableStringBuilder("hello")
        InlineFormatter.setColor(text, 0, 5, GREEN)
        InlineFormatter.toggle(text, 1, 4, InlineStyle.STRIKETHROUGH)
        InlineFormatter.toggle(text, 1, 4, InlineStyle.STRIKETHROUGH)
        assertEquals(listOf(SpanData.Color(0, 5, GREEN)), SpanCodec.extract(text))
    }

    @Test
    fun newLineAfterHebrew_getsRtlMark_andEnglishLineDoesNot() {
        val hebrew = SpannableStringBuilder("שלום\n")
        assertEquals(6, LineDirection.continueFromLineAbove(hebrew, 5))
        assertEquals("שלום\n$RLM", hebrew.toString())

        val english = SpannableStringBuilder("hello\n")
        assertNull(LineDirection.continueFromLineAbove(english, 6))
    }

    @Test
    fun newListItemAfterHebrew_putsMarkAfterTheMarker_andEnterOnItEndsTheList() {
        val text = SpannableStringBuilder("- שלום\n")
        val caret = ListFormatter.onNewline(text, 6)!!
        assertEquals(caret + 1, LineDirection.continueFromLineAbove(text, caret))
        assertEquals("- שלום\n- $RLM", text.toString())

        text.append("\n")
        assertEquals(7, ListFormatter.onNewline(text, text.length - 1))
        assertEquals("- שלום\n", text.toString())
    }

    @Test
    fun rtlMark_isRemovedOnceTheLineHasLetters() {
        val text = SpannableStringBuilder("שלום\n${RLM}abc")
        LineDirection.removeFromWrittenLines(text, 6, 9)
        assertEquals("שלום\nabc", text.toString())
    }

    @Test
    fun emptyListItem_isAsTallAsANormalLine() {
        val paint = TextPaint().apply { textSize = 48f }
        val normal = lineHeight(SpannableStringBuilder("x"), paint)
        val item = SpannableStringBuilder("- ").also(MarkerRenderer::rerender)
        assertTrue(lineHeight(item, paint) >= normal)
    }

    private fun lineHeight(text: CharSequence, paint: TextPaint): Int {
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, 1000)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .build()
        return layout.getLineBottom(0) - layout.getLineTop(0)
    }

    private companion object {
        const val GREEN = 0xFF51CF66.toInt()
        const val RLM = LineDirection.RTL_MARK
    }
}
