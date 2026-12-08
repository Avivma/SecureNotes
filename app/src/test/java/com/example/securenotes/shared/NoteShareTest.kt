package com.example.securenotes.shared

import com.example.securenotes.shared.data.richtext.RecordingToken
import com.example.securenotes.shared.share.NoteShare
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NoteShareTest {

    @Test
    fun theTitleComesFirst_thenAnEmptyLine_thenTheText() {
        val share = NoteShare.of("Shopping", "milk\nbread")

        assertEquals("Shopping", share?.subject)
        assertEquals("Shopping\n\nmilk\nbread", share?.text)
    }

    @Test
    fun listLinesKeepTheirMarks() {
        val share = NoteShare.of("", "- milk\n- bread\n1. first\n2. second")

        assertEquals("- milk\n- bread\n1. first\n2. second", share?.text)
    }

    @Test
    fun aNoteWithoutATitleIsOnlyItsText_andOneWithoutTextOnlyItsTitle() {
        assertEquals("milk", NoteShare.of("  ", "milk\n")?.text)
        assertEquals("Shopping", NoteShare.of("Shopping", "")?.text)
    }

    @Test
    fun aLineThatHoldsARecordingIsLeftOut() {
        val recording = RecordingToken.of("123e4567-e89b-12d3-a456-426614174000")

        val share = NoteShare.of("", "before\n$recording\nafter")

        assertEquals("before\nafter", share?.text)
    }

    @Test
    fun anEmptyNoteHasNothingToShare() {
        assertNull(NoteShare.of("", " \n"))
        assertNull(NoteShare.of("", RecordingToken.of("123e4567-e89b-12d3-a456-426614174000")))
    }
}
