package com.example.securenotes.features.recordings

import com.example.securenotes.features.recordings.domain.InlineState
import org.junit.Assert.assertEquals
import org.junit.Test

class InlineStateTest {

    @Test
    fun zero_whichEveryRecordingStartsWith_isSmallAndClosed() {
        assertEquals(InlineState(isSmall = true, isMessageOpen = false), InlineState.fromInt(0))
        assertEquals(0, InlineState().toInt())
    }

    @Test
    fun everyState_comesBackTheSameFromItsNumber() {
        for (isSmall in listOf(true, false)) {
            for (isOpen in listOf(true, false)) {
                val state = InlineState(isSmall, isOpen)
                assertEquals(state, InlineState.fromInt(state.toInt()))
            }
        }
    }

    @Test
    fun makingItSmall_keepsWhetherTheMessageWasOpen() {
        val open = InlineState(isSmall = false, isMessageOpen = true)

        val small = InlineState.fromInt(open.copy(isSmall = true).toInt())

        assertEquals(true, small.isMessageOpen)
    }
}
