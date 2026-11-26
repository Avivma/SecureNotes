package com.example.securenotes.features.recordings.data

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The folder `recordings` of the app's private storage, which other apps cannot
 * read. Each recording is one sound file in it.
 */
@Singleton
class RecordingFiles @Inject constructor(@ApplicationContext context: Context) {

    private val folder = File(context.filesDir, FOLDER_NAME)

    /** A file for a new recording. Nothing is written yet. */
    fun newFile(): File {
        folder.mkdirs()
        return File(folder, UUID.randomUUID().toString() + FILE_EXTENSION)
    }

    fun fileNamed(fileName: String) = File(folder, fileName)

    private companion object {
        const val FOLDER_NAME = "recordings"
        const val FILE_EXTENSION = ".m4a"
    }
}
