package com.example.securenotes.navigation

import com.example.securenotes.shared.utils.Consts

sealed class Navigation {
    data object ToBiometric : Navigation()
    data object ToMain : Navigation()
    data class ToModifyNote(
        val noteId: Int = Consts.NO_ID,
        val searchText: String = ""
    ) : Navigation()
    /**
     * The screen with all the voice recordings of one saved note.
     * @param highlightUuid a recording that was just made: the screen scrolls to it and lights it up.
     */
    data class ToNoteRecordings(
        val noteId: Int,
        val startRecording: Boolean = false,
        val highlightUuid: String = "",
    ) : Navigation()
    data object ToSearch : Navigation()
    data object ToBackup : Navigation()
    /** The fingerprint and the pattern that open the app. */
    data object ToAppLock : Navigation()
    data object ToSettings : Navigation()
    data object Back : Navigation()
}
