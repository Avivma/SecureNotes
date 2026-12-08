package com.example.securenotes.features.transcript.data

import java.io.File

/**
 * Which kind of sound a file holds, told from its first bytes. The app's own
 * recordings are `.m4a`, but a sound that another app shared keeps its own
 * kind (a voice message is usually Ogg), whatever the file is called.
 */
object AudioKind {

    /** The name of the file's kind in the AI service's list of sound types. */
    fun mimeOf(file: File): String = runCatching {
        file.inputStream().use { input ->
            val head = ByteArray(HEAD_SIZE)
            val read = input.read(head)
            mimeOf(head.copyOf(read.coerceAtLeast(0)))
        }
    }.getOrDefault(GeminiWire.RECORDING_MIME)

    fun mimeOf(head: ByteArray): String = when {
        head.has(0, "OggS") -> "audio/ogg"
        head.has(0, "RIFF") && head.has(8, "WAVE") -> "audio/wav"
        head.has(0, "fLaC") -> "audio/flac"
        head.has(0, "#!AMR") -> "audio/amr"
        head.has(0, "ID3") -> "audio/mp3"
        head.has(4, "ftyp") -> GeminiWire.RECORDING_MIME
        // A bare stream of sound frames: AAC and MP3 begin alike and differ in the second byte.
        head.size >= 2 && head[0] == 0xFF.toByte() && head[1].toInt() and 0xF6 == 0xF0 -> "audio/aac"
        head.size >= 2 && head[0] == 0xFF.toByte() && head[1].toInt() and 0xE0 == 0xE0 -> "audio/mp3"
        else -> GeminiWire.RECORDING_MIME
    }

    private fun ByteArray.has(at: Int, letters: String): Boolean =
        size >= at + letters.length && letters.indices.all { this[at + it] == letters[it].code.toByte() }

    private const val HEAD_SIZE = 12
}
