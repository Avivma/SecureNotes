package com.example.securenotes.backup.store

import android.content.Context
import androidx.core.content.edit

/** What the :backup module remembers between app runs. */
class BackupPrefs(context: Context, fileName: String = FILE_NAME) {

    private val prefs = context.getSharedPreferences(fileName, Context.MODE_PRIVATE)

    var accountEmail: String?
        get() = prefs.getString(KEY_ACCOUNT_EMAIL, null)
        set(value) = prefs.edit { putString(KEY_ACCOUNT_EMAIL, value) }

    var folderId: String?
        get() = prefs.getString(KEY_FOLDER_ID, null)
        set(value) = prefs.edit { putString(KEY_FOLDER_ID, value) }

    var folderName: String?
        get() = prefs.getString(KEY_FOLDER_NAME, null)
        set(value) = prefs.edit { putString(KEY_FOLDER_NAME, value) }

    /** Epoch millis of the last successful backup, or 0. */
    var lastBackupAt: Long
        get() = prefs.getLong(KEY_LAST_BACKUP_AT, 0L)
        set(value) = prefs.edit { putLong(KEY_LAST_BACKUP_AT, value) }

    /** Forgets everything, e.g. on disconnect. */
    fun clear() = prefs.edit { clear() }

    private companion object {
        const val FILE_NAME = "drive_backup"
        const val KEY_ACCOUNT_EMAIL = "account_email"
        const val KEY_FOLDER_ID = "folder_id"
        const val KEY_FOLDER_NAME = "folder_name"
        const val KEY_LAST_BACKUP_AT = "last_backup_at"
    }
}
