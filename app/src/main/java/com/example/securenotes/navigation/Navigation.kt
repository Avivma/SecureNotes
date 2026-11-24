package com.example.securenotes.navigation

import com.example.securenotes.shared.utils.Consts

sealed class Navigation {
    data object ToBiometric : Navigation()
    data object ToMain : Navigation()
    data class ToModifyNote(
        val noteId: Int = Consts.NO_ID,
        val searchText: String = ""
    ) : Navigation()
    data object ToSearch : Navigation()
    data object ToBackup : Navigation()
    data object Back : Navigation()
}
