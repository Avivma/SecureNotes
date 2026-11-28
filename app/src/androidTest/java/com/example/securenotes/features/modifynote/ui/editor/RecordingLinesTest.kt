package com.example.securenotes.features.modifynote.ui.editor

import android.text.Spanned
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.securenotes.features.modifynote.ui.editor.model.EditorSnapshot
import com.example.securenotes.features.modifynote.ui.editor.model.FormatAction
import com.example.securenotes.features.modifynote.ui.editor.model.HeadingLevel
import com.example.securenotes.features.modifynote.ui.editor.model.ListType
import com.example.securenotes.features.modifynote.ui.editor.recording.RecordingLineSpan
import com.example.securenotes.shared.data.richtext.RecordingToken
import com.example.securenotes.shared.data.richtext.SpanData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** A recording placed in the note's text, driven through the real controller and a real EditText. */
@RunWith(AndroidJUnit4::class)
class RecordingLinesTest {

    private lateinit var editText: FormatAwareEditText
    private lateinit var controller: FormattingController
    private var lastSnapshot: EditorSnapshot? = null
    private var snapshots = 0

    /** What the editor asked to remove, and the edit that removes it. */
    private var askedToRemove: Set<String>? = null
    private var proceed: (() -> Unit)? = null

    private val a = "11111111-1111-1111-1111-111111111111"
    private val b = "22222222-2222-2222-2222-222222222222"
    private val tokenA = RecordingToken.of(a)
    private val tokenB = RecordingToken.of(b)

    @Before
    fun setUp() = onMain {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        editText = FormatAwareEditText(context)
        controller = FormattingController(
            editText = editText,
            onSnapshotCaptured = { snapshot, _ ->
                lastSnapshot = snapshot
                snapshots++
            },
            onActiveStateChanged = {},
            onRecordingRemovalRequested = { uuids, proceedWithIt ->
                askedToRemove = uuids
                proceed = proceedWithIt
            },
        )
        controller.attach()
    }

    // ── Placing ─────────────────────────────────────────────────────────

    @Test
    fun recording_goesBeneathTheCaretsLine_andTheCaretBelowIt() = onMain {
        type("first\nsecond")
        editText.setSelection(2)

        controller.perform(FormatAction.InsertRecording(a))

        assertEquals("first\n$tokenA\nsecond", text())
        assertEquals("first\n$tokenA\n".length, editText.selectionStart)
        assertEquals(listOf(a), recordingLines())
    }

    @Test
    fun recording_onTheLastLine_getsALineBelowForTheCaret() = onMain {
        type("שלום")

        controller.perform(FormatAction.InsertRecording(a))

        assertEquals("שלום\n$tokenA\n", text())
        assertEquals(text().length, editText.selectionStart)
    }

    @Test
    fun recording_onAnEmptyLine_takesThatLine() = onMain {
        controller.perform(FormatAction.InsertRecording(a))
        assertEquals("$tokenA\n", text())

        type("x\n")
        controller.perform(FormatAction.InsertRecording(b))
        assertEquals("$tokenA\nx\n$tokenB\n", text())
    }

    @Test
    fun placing_isOneUndoStep() = onMain {
        type("ab")
        val before = snapshots

        controller.perform(FormatAction.InsertRecording(a))

        assertEquals(before + 1, snapshots)
        assertEquals("ab\n$tokenA\n", lastSnapshot?.text)
    }

    @Test
    fun recordingBeneathAHeading_isNotAHeading_andTheHeadingStays() = onMain {
        type("Title\nbody")
        editText.setSelection(1)
        controller.perform(FormatAction.SetHeading(HeadingLevel.H1))

        controller.perform(FormatAction.InsertRecording(a))

        assertEquals("Title\n$tokenA\nbody", text())
        assertEquals(listOf(SpanData.H1(0, 6)), lastSnapshot?.spans)
    }

    @Test
    fun loadedNote_showsItsRecordingLines() = onMain {
        controller.applySnapshot(EditorSnapshot(text = "x\n$tokenA\nשלום\n$tokenB\n"))

        assertEquals(listOf(a, b), recordingLines())
    }

    // ── The caret ───────────────────────────────────────────────────────

    @Test
    fun caret_neverStandsOnARecordingLine() = onMain {
        controller.applySnapshot(EditorSnapshot(text = "ab\n$tokenA\ncd"))
        val below = "ab\n$tokenA\n".length

        editText.setSelection(0)
        editText.setSelection(3 + 5) // coming down, inside the token
        assertEquals(below, editText.selectionStart)

        editText.setSelection(3 + 5) // coming up
        assertEquals(2, editText.selectionStart)
    }

    // ── Removing ────────────────────────────────────────────────────────

    @Test
    fun backspaceBeneathARecording_asksFirst_andChangesNothing() = onMain {
        controller.applySnapshot(EditorSnapshot(text = "ab\n$tokenA\ncd"))
        val before = snapshots
        editText.setSelection("ab\n$tokenA\n".length)

        backspace(1)

        assertEquals(setOf(a), askedToRemove)
        assertEquals("ab\n$tokenA\ncd", text())
        assertEquals(listOf(a), recordingLines())
        assertEquals("nothing to undo", before, snapshots)
    }

    @Test
    fun afterYes_theRecordingsWholeLineGoes_inOneStep() = onMain {
        controller.applySnapshot(EditorSnapshot(text = "ab\n$tokenA\ncd"))
        val before = snapshots
        editText.setSelection("ab\n$tokenA\n".length)
        backspace(1)

        proceed!!()

        assertEquals("ab\ncd", text())
        assertEquals(3, editText.selectionStart)
        assertEquals(before + 1, snapshots)
        assertTrue(recordingLines().isEmpty())
    }

    @Test
    fun deletingASelectionWithARecordingInIt_asks_andThenDeletesAllOfIt() = onMain {
        val text = "one\n$tokenA\ntwo\nthree"
        controller.applySnapshot(EditorSnapshot(text = text))

        // From the middle of "one" to the middle of "two".
        editText.text!!.delete(2, "one\n$tokenA\ntw".length)
        assertEquals(setOf(a), askedToRemove)
        assertEquals(text, text())

        proceed!!()
        assertEquals("ono\nthree", text())
    }

    @Test
    fun cutThroughTheMiddleOfAToken_stillTakesTheWholeLine() = onMain {
        controller.applySnapshot(EditorSnapshot(text = "ab\n$tokenA\ncd"))

        editText.text!!.delete(3 + 10, 3 + 20)
        assertEquals("ab\n$tokenA\ncd", text())

        proceed!!()
        assertEquals("ab\ncd", text())
    }

    @Test
    fun recordingShownTwice_losesOneLine_withoutAsking() = onMain {
        controller.applySnapshot(EditorSnapshot(text = "$tokenA\nx\n$tokenA\n"))
        editText.setSelection(text().length)

        backspace(1)

        assertNull(askedToRemove)
        assertEquals("$tokenA\nx\n", text())
    }

    @Test
    fun recordingDeletedElsewhere_leavesTheText() = onMain {
        controller.applySnapshot(EditorSnapshot(text = "ab\n$tokenA\ncd\n$tokenB\n"))

        controller.removeRecordings(setOf(a))

        assertEquals("ab\ncd\n$tokenB\n", text())
        assertEquals(listOf(b), recordingLines())
    }

    // ── Editing around it ───────────────────────────────────────────────

    @Test
    fun deleteAtTheEndOfTheLineAbove_doesNotJoinItToTheRecording() = onMain {
        controller.applySnapshot(EditorSnapshot(text = "ab\n$tokenA\ncd"))

        editText.text!!.delete(2, 3) // the line break between "ab" and the recording

        assertNull(askedToRemove)
        assertEquals("ab\n$tokenA\ncd", text())
        assertEquals(listOf(a), recordingLines())
    }

    @Test
    fun textPutRightAfterAToken_goesToItsOwnLine() = onMain {
        controller.applySnapshot(EditorSnapshot(text = "ab\n$tokenA\ncd"))

        editText.text!!.insert("ab\n$tokenA".length, "x")

        assertEquals("ab\n$tokenA\nx\ncd", text())
        assertEquals(listOf(a), recordingLines())
    }

    @Test
    fun listAndHeading_skipRecordingLines() = onMain {
        controller.applySnapshot(EditorSnapshot(text = "ab\n$tokenA\ncd"))
        editText.setSelection(0, text().length)

        controller.perform(FormatAction.ToggleList(ListType.BULLET))
        assertEquals("- ab\n$tokenA\n- cd", text())

        controller.perform(FormatAction.SetHeading(HeadingLevel.H2))
        assertEquals(2, lastSnapshot?.spans?.count { it is SpanData.H2 })
        assertEquals(listOf(a), recordingLines())
    }

    // ── Helpers ─────────────────────────────────────────────────────────

    private fun text(): String = editText.text.toString()

    /** The uuids of the lines the editor draws as recordings, top to bottom. */
    private fun recordingLines(): List<String> {
        val spanned = editText.text as Spanned
        return spanned.getSpans(0, spanned.length, RecordingLineSpan::class.java)
            .sortedBy { spanned.getSpanStart(it) }
            .map { it.uuid }
    }

    private fun type(chars: String) {
        chars.forEach { c ->
            val caret = editText.selectionStart.coerceAtLeast(0)
            editText.text!!.insert(caret, c.toString())
        }
    }

    private fun backspace(count: Int) {
        repeat(count) {
            val caret = editText.selectionStart
            editText.text!!.delete(caret - 1, caret)
        }
    }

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
}
