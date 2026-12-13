package com.example.securenotes.shared

import com.example.securenotes.features.modifynote.ui.editor.fold.FoldEdits
import com.example.securenotes.features.transcript.domain.SuggestTitleUseCase
import com.example.securenotes.shared.data.richtext.FoldToken
import com.example.securenotes.shared.share.NoteShare
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FoldTokenTest {

    private val closed = FoldToken.header("Apartment", isOpen = false)
    private val open = FoldToken.header("Apartment", isOpen = true)
    private val end = FoldToken.END

    @Test
    fun aFoldIsFoundWithItsShortLine_itsState_andWhereItsLinesAre() {
        val text = "before\n$closed\nline one\nline two\n$end\nafter"

        val fold = FoldToken.findAll(text).single()

        assertEquals("Apartment", fold.title)
        assertFalse(fold.isOpen)
        assertEquals("line one\nline two", text.substring(fold.bodyStart, fold.bodyEnd))
        assertEquals(closed, text.substring(fold.headerStart, fold.headerEnd))
        assertEquals(end, text.substring(fold.endStart, fold.endEnd))
    }

    @Test
    fun anOpenFoldIsOpen_andSeveralFoldsComeInOrder() {
        val text = "$open\na\n$end\nbetween\n${FoldToken.header("Second", false)}\nb\n$end\n"

        val folds = FoldToken.findAll(text)

        assertEquals(listOf("Apartment", "Second"), folds.map { it.title })
        assertEquals(listOf(true, false), folds.map { it.isOpen })
    }

    @Test
    fun theShortLineIsOneLineWithoutTheTokensOwnBrackets() {
        val header = FoldToken.header("  two\nlines ⟦x⟧ ", isOpen = false)

        assertEquals("two lines x", FoldToken.findAll("$header\nbody\n$end").single().title)
    }

    @Test
    fun tokensThatPairUp_eachAloneOnItsLine_areWellFormed() {
        assertTrue(FoldToken.isWellFormed("no folds here"))
        assertTrue(FoldToken.isWellFormed("$closed\nbody\n$end\n"))
        assertTrue(FoldToken.isWellFormed("a\n$closed\nbody\n$end\nb\n$open\nc\n$end"))
    }

    @Test
    fun aTokenWithoutItsPartner_orNotAloneOnItsLine_isNotWellFormed() {
        assertFalse(FoldToken.isWellFormed("$closed\nbody\n"))
        assertFalse(FoldToken.isWellFormed("body\n$end\n"))
        assertFalse(FoldToken.isWellFormed("$closed\n$open\nbody\n$end\n$end"))
        assertFalse(FoldToken.isWellFormed("text$closed\nbody\n$end"))
        assertFalse(FoldToken.isWellFormed("$closed\nbody\n$end text"))
    }

    @Test
    fun outsideTheEditorAFoldIsItsShortLineFollowedByItsLines() {
        val text = "before\n$closed\nline one\nline two\n$end\nafter"

        assertEquals("before\nApartment\nline one\nline two\nafter", FoldToken.toPlain(text))
        assertEquals("Apartment\nbody", FoldToken.toPlain("$open\nbody\n$end"))
        assertEquals("plain", FoldToken.toPlain("plain"))
    }

    @Test
    fun aSharedNoteCarriesTheFoldedTextInFull() {
        val share = NoteShare.of("Trip", "before\n$closed\nkey is in the box\n$end\nafter")

        assertEquals("Trip\n\nbefore\nApartment\nkey is in the box\nafter", share?.text)
    }

    @Test
    fun theLineToStartFromIsTheFirstFewWords() {
        assertEquals("The apartment is on Rua da Rosa", FoldToken.firstWords("The apartment is on Rua da Rosa, third floor."))
        assertEquals("one two three four five six seven", FoldToken.firstWords("\n\none two three four five six seven eight nine"))
        assertEquals("milk", FoldToken.firstWords("- milk\n- bread"))
        assertEquals("", FoldToken.firstWords("  \n"))
    }

    @Test
    fun aRangeTouchesATokenOnlyWhereTheTokenIs() {
        val text = "ab\n$closed\nbody\n$end\ncd"
        val bodyStart = text.indexOf("body")

        assertFalse(FoldToken.touchesToken(text, 0, 2))
        assertFalse(FoldToken.touchesToken(text, bodyStart, bodyStart + 4))
        assertTrue(FoldToken.touchesToken(text, 0, 5))
        assertTrue(FoldToken.touchesToken(text, bodyStart, text.length))
    }

    @Test
    fun aPlaceInTheTextIsHiddenOnlyByTheClosedFoldItIsIn() {
        val text = "ab\n$closed\nbody\n$end\ncd\n$open\nseen\n$end\n${FoldToken.header("Third", false)}\nlast\n$end"

        assertEquals(null, FoldEdits.closedFoldHiding(text, 0))
        assertEquals(0, FoldEdits.closedFoldHiding(text, text.indexOf("body")))
        assertEquals(0, FoldEdits.closedFoldHiding(text, text.indexOf("body") + 3))
        assertEquals(null, FoldEdits.closedFoldHiding(text, text.indexOf("cd")))
        assertEquals(null, FoldEdits.closedFoldHiding(text, text.indexOf("seen")))
        assertEquals(2, FoldEdits.closedFoldHiding(text, text.indexOf("last")))
    }

    @Test
    fun aSuggestedShortLineIsCleanedToOneShortLine() {
        assertEquals("Apartment key and wifi", SuggestTitleUseCase.cleaned("\"Apartment key and wifi.\"\nmore"))
        assertEquals("a b c d e f g h", SuggestTitleUseCase.cleaned("a b c d e f g h i j"))
        assertEquals("", SuggestTitleUseCase.cleaned(" \n "))
    }
}
