package com.example.securenotes.features.transcript

import com.example.securenotes.features.transcript.data.AudioKind
import org.junit.Assert.assertEquals
import org.junit.Test

class AudioKindTest {

    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

    @Test
    fun theKindIsToldFromTheFirstBytes() {
        assertEquals("audio/ogg", AudioKind.mimeOf("OggS....".toByteArray()))
        assertEquals("audio/wav", AudioKind.mimeOf("RIFF1234WAVE".toByteArray()))
        assertEquals("audio/flac", AudioKind.mimeOf("fLaC....".toByteArray()))
        assertEquals("audio/mp3", AudioKind.mimeOf("ID3.....".toByteArray()))
        assertEquals("audio/mp3", AudioKind.mimeOf(bytes(0xFF, 0xFB, 0x90, 0x00)))
        assertEquals("audio/aac", AudioKind.mimeOf(bytes(0xFF, 0xF1, 0x50, 0x80)))
    }

    @Test
    fun theAppsOwnRecordings_andAnythingUnknown_areM4a() {
        assertEquals("audio/m4a", AudioKind.mimeOf(bytes(0, 0, 0, 0x18) + "ftypmp42".toByteArray()))
        assertEquals("audio/m4a", AudioKind.mimeOf(ByteArray(0)))
        assertEquals("audio/m4a", AudioKind.mimeOf("hello world!".toByteArray()))
    }
}
