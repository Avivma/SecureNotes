package com.example.securenotes.shared

import com.example.securenotes.shared.data.richtext.RecordingToken
import com.example.securenotes.shared.data.richtext.RichContent
import com.example.securenotes.shared.data.richtext.SpanData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordingTokenTest {

    private val a = "11111111-1111-1111-1111-111111111111"
    private val b = "22222222-2222-2222-2222-222222222222"
    private val tokenA = RecordingToken.of(a)
    private val tokenB = RecordingToken.of(b)

    @Test
    fun tokens_areFound_withTheirPlace() {
        val text = "hello\n$tokenA\nשלום\n$tokenB\n"

        val found = RecordingToken.findAll(text)

        assertEquals(listOf(a, b), found.map { it.uuid })
        assertEquals(tokenA, text.substring(found[0].start, found[0].end))
        assertEquals(setOf(a, b), RecordingToken.uuidsIn(text))
    }

    @Test
    fun textThatOnlyLooksLikeAToken_isNotOne() {
        assertTrue(RecordingToken.findAll("⟦rec:not-a-uuid⟧ and ⟦rec:$a").isEmpty())
    }

    @Test
    fun aLine_isARecordingLine_onlyWhenItHoldsNothingElse() {
        val text = "$tokenA\nx$tokenA"

        assertTrue(RecordingToken.isLine(text, 0, tokenA.length))
        assertFalse(RecordingToken.isLine(text, tokenA.length + 1, text.length))
        assertFalse(RecordingToken.isLine("", 0, 0))
    }

    @Test
    fun plainText_saysRecording_insteadOfTheToken() {
        assertEquals("before\n(recording)\nafter", RecordingToken.toPlain("before\n$tokenA\nafter"))
        assertEquals("no recordings here", RecordingToken.toPlain("no recordings here"))
    }

    @Test
    fun copiedNote_pointsAtTheCopies_andKeepsWhatHasNoCopy() {
        val copyOfA = "33333333-3333-3333-3333-333333333333"

        val text = RecordingToken.withUuidsReplaced("x\n$tokenA\n$tokenB\n", mapOf(a to copyOfA))

        assertEquals("x\n${RecordingToken.of(copyOfA)}\n$tokenB\n", text)
    }

    @Test
    fun removingARecording_takesItsWholeLine_andMovesTheFormattingAfterIt() {
        val text = "ab\n$tokenA\ncd"
        val cdStart = text.length - 2
        val content = RichContent(text, listOf(SpanData.Bold(0, 2), SpanData.Italic(cdStart, cdStart + 2)))

        val result = RecordingToken.removedFrom(content, a)!!

        assertEquals("ab\ncd", result.text)
        assertEquals(listOf(SpanData.Bold(0, 2), SpanData.Italic(3, 5)), result.spans)
    }

    @Test
    fun removingTheLastLine_takesTheLineBreakBeforeIt() {
        assertEquals("ab", RecordingToken.removedFrom(RichContent("ab\n$tokenA"), a)!!.text)
        assertEquals("", RecordingToken.removedFrom(RichContent(tokenA), a)!!.text)
    }

    @Test
    fun removingARecordingShownTwice_takesBothLines() {
        assertEquals("x\n", RecordingToken.removedFrom(RichContent("$tokenA\nx\n$tokenA\n"), a)!!.text)
    }

    @Test
    fun removingARecordingTheTextDoesNotShow_changesNothing() {
        assertNull(RecordingToken.removedFrom(RichContent("ab\n$tokenA\n"), b))
    }
}
