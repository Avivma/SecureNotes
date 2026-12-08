package com.example.securenotes.features.share.data

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.IntentCompat
import com.example.securenotes.core.utils.L
import com.example.securenotes.features.share.domain.IncomingShare
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.UUID
import javax.inject.Inject

/**
 * Reads what another app shared out of its Intent. A shared file can only be
 * read while the screen that received it is open, so a sound file is copied
 * into the app's own storage right away.
 */
class IncomingShareReader @Inject constructor(@ApplicationContext private val context: Context) {

    private val folder = File(context.cacheDir, FOLDER_NAME)

    /** @return `null` if there is nothing in it the app can keep. Not for the main thread. */
    fun read(intent: Intent): IncomingShare? {
        if (intent.action != Intent.ACTION_SEND) return null
        val type = intent.type.orEmpty()
        val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT).orEmpty()
        var text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString().orEmpty()
        var audio: File? = null
        var audioName = ""

        // Only a file that the other app hands over through Android; never a plain path.
        val stream = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
            ?.takeIf { it.scheme == "content" }
        if (stream != null) {
            try {
                when {
                    type.startsWith("audio/") -> {
                        audio = copyOf(stream)
                        audioName = nameOf(stream)
                    }
                    type.startsWith("text/") && text.isEmpty() -> text = textOf(stream)
                }
            } catch (e: IOException) {
                L.e("$TAG - could not read the shared file: ${e.message}")
            } catch (e: SecurityException) {
                L.e("$TAG - not allowed to read the shared file: ${e.message}")
            }
        }
        if (text.isBlank() && audio == null) return null
        return IncomingShare(subject, text, audio, audioName, audio?.let(::durationOf) ?: 0L)
    }

    private fun open(uri: Uri): InputStream =
        context.contentResolver.openInputStream(uri) ?: throw IOException("no stream")

    private fun copyOf(uri: Uri): File {
        // Whatever an earlier share left here was never picked up.
        folder.listFiles()?.forEach { it.delete() }
        folder.mkdirs()
        val copy = File(folder, UUID.randomUUID().toString())
        try {
            open(uri).use { input ->
                copy.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > MAX_AUDIO_BYTES) throw IOException("too large")
                        output.write(buffer, 0, read)
                    }
                    if (total == 0L) throw IOException("empty")
                }
            }
        } catch (e: IOException) {
            copy.delete()
            throw e
        }
        return copy
    }

    private fun textOf(uri: Uri): String = open(uri).use { input ->
        val bytes = ByteArray(MAX_TEXT_BYTES)
        var size = 0
        while (size < bytes.size) {
            val read = input.read(bytes, size, bytes.size - size)
            if (read < 0) break
            size += read
        }
        String(bytes, 0, size, Charsets.UTF_8)
    }

    private fun nameOf(uri: Uri): String = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull().orEmpty()

    private fun durationOf(file: File): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.path)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (e: RuntimeException) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    private companion object {
        const val TAG = "IncomingShareReader"
        const val FOLDER_NAME = "incoming_share"
        const val MAX_AUDIO_BYTES = 200L * 1024 * 1024
        const val MAX_TEXT_BYTES = 512 * 1024
    }
}
