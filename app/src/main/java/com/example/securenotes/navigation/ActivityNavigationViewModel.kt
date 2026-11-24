package com.example.securenotes.navigation

import androidx.lifecycle.ViewModel
import androidx.navigation.NavHostController
import com.example.securenotes.shared.utils.Consts
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class ActivityNavigationViewModel @Inject constructor() : ViewModel() {

    private var navController: NavHostController? = null

    fun setNavController(controller: NavHostController) {
        navController = controller
    }

    fun navigateTo(navigation: Navigation) {
        val nav = navController ?: return
        when (navigation) {
            Navigation.ToBiometric -> nav.navigate(ScreensRoute.Biometric) {
                popUpTo(0) { inclusive = false }
            }
            Navigation.ToMain -> nav.navigate(ScreensRoute.Main) {
                popUpTo(ScreensRoute.Biometric) { inclusive = true }
            }
            is Navigation.ToModifyNote -> nav.navigate(
                ScreensRoute.ModifyNote(navigation.noteId, navigation.searchText)
            ) {
                popUpTo(ScreensRoute.Main) { inclusive = false }
            }
            Navigation.ToSearch -> nav.navigate(ScreensRoute.Search)
            Navigation.ToBackup -> nav.navigate(ScreensRoute.Backup)
            Navigation.Back -> nav.popBackStack()
        }
    }
}
