package com.example.securenotes.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import com.example.securenotes.core.di.IODispatcher
import com.example.securenotes.core.utils.L
import com.example.securenotes.features.share.domain.IncomingShares
import com.example.securenotes.features.share.domain.SaveIncomingShareUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

/** The places of the home screen, in their order in the bottom bar. "Recent" is an order of the notes inside NOTES, not a place. */
enum class HomeTab { NOTES, REMINDERS, RECORDINGS }

@HiltViewModel
class ActivityNavigationViewModel @Inject constructor(
    private val incomingShares: IncomingShares,
    private val saveIncomingShare: SaveIncomingShareUseCase,
    @IODispatcher private val ioDispatcher: CoroutineDispatcher,
) : ViewModel() {

    private val _message = MutableSharedFlow<String>(extraBufferCapacity = 1)

    /** Something to tell the user, whatever screen is open. */
    val message: SharedFlow<String> = _message.asSharedFlow()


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
                openShared()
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

    /** What another app shared becomes a note, unless the fingerprint screen is (still) in front. */
    fun openSharedIfUnlocked() {
        val destination = navController?.currentDestination ?: return
        if (destination.hasRoute<ScreensRoute.Biometric>()) return
        openShared()
    }

    /** Saves the waiting share as a new note and opens that note. */
    private fun openShared() {
        val share = incomingShares.take() ?: return
        viewModelScope.launch {
            val noteId = withContext(ioDispatcher) {
                runCatching { saveIncomingShare(share) }
                    .onFailure { L.e("ActivityNavigationViewModel - could not save the share: ${it.message}") }
                    .getOrNull()
            }
            if (noteId == null || noteId <= 0) {
                _message.tryEmit("Could not save what was shared")
                return@launch
            }
            _message.tryEmit("Saved as a new note")
            // Locked meanwhile: the note is saved, and is in the list after the entrance.
            val destination = navController?.currentDestination
            if (destination != null && !destination.hasRoute<ScreensRoute.Biometric>()) {
                navigateTo(Navigation.ToModifyNote(noteId))
            }
        }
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
