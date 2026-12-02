package com.example.securenotes.navigation

import androidx.lifecycle.ViewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

/** The places of the home screen, in their order in the bottom bar. "Recent" is an order of the notes inside NOTES, not a place. */
enum class HomeTab { NOTES, REMINDERS, RECORDINGS }

@HiltViewModel
class ActivityNavigationViewModel @Inject constructor() : ViewModel() {

    private var navController: NavHostController? = null

    /** A tab to show as soon as the app is unlocked (the user tapped a reminder's notification). */
    private var tabToOpen: HomeTab? = null

    private val _requestedHomeTab = MutableStateFlow<HomeTab?>(null)

    /** The tab the home screen should switch to; it calls [onHomeTabShown] once it did. */
    val requestedHomeTab: StateFlow<HomeTab?> = _requestedHomeTab.asStateFlow()

    fun setNavController(controller: NavHostController) {
        navController = controller
    }

    fun navigateTo(navigation: Navigation) {
        val nav = navController ?: return
        when (navigation) {
            Navigation.ToBiometric -> nav.navigate(ScreensRoute.Biometric) {
                popUpTo(0) { inclusive = false }
            }
            Navigation.ToMain -> {
                nav.navigate(ScreensRoute.Main) {
                    popUpTo(ScreensRoute.Biometric) { inclusive = true }
                }
                openRequestedTab()
            }
            is Navigation.ToModifyNote -> nav.navigate(
                ScreensRoute.ModifyNote(navigation.noteId, navigation.searchText)
            ) {
                popUpTo(ScreensRoute.Main) { inclusive = false }
            }
            is Navigation.ToNoteRecordings -> nav.navigate(
                ScreensRoute.NoteRecordings(navigation.noteId, navigation.startRecording, navigation.highlightUuid),
            )
            Navigation.ToSearch -> nav.navigate(ScreensRoute.Search)
            Navigation.ToBackup -> nav.navigate(ScreensRoute.Backup)
            Navigation.ToAppLock -> nav.navigate(ScreensRoute.AppLock)
            Navigation.ToSettings -> nav.navigate(ScreensRoute.Settings)
            Navigation.Back -> nav.popBackStack()
        }
    }

    /** Remembers the tab; it opens right away if the app is unlocked, otherwise after the fingerprint check. */
    fun requestHomeTab(tab: HomeTab) {
        tabToOpen = tab
    }

    /** Opens the requested tab unless the fingerprint screen is (still) in front. */
    fun openRequestedTabIfUnlocked() {
        val destination = navController?.currentDestination ?: return
        if (destination.hasRoute<ScreensRoute.Biometric>()) return
        openRequestedTab()
    }

    fun onHomeTabShown() {
        _requestedHomeTab.value = null
    }

    private fun openRequestedTab() {
        val tab = tabToOpen ?: return
        tabToOpen = null
        // Whatever screen is open on top of the home screen is closed first.
        navController?.popBackStack(ScreensRoute.Main, inclusive = false)
        _requestedHomeTab.value = tab
    }
}
