package com.example.securenotes.navigation

import androidx.compose.runtime.Composable
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.example.securenotes.features.backup.ui.screen.BackupScreen
import com.example.securenotes.features.biometric.ui.compose.BiometricScreen
import com.example.securenotes.features.home.ui.screen.HomeScreen
import com.example.securenotes.features.applock.ui.AppLockScreen
import com.example.securenotes.features.modifynote.ui.screen.ModifyNoteScreen
import com.example.securenotes.features.settings.ui.SettingsScreen
import com.example.securenotes.features.recordings.ui.NoteRecordingsScreen
import com.example.securenotes.shared.search.ui.compose.SearchScreen
import com.example.securenotes.shared.utils.Consts
import kotlinx.serialization.Serializable

@Composable
fun AppNavGraph(navController: NavHostController) {
    NavHost(navController = navController, startDestination = ScreensRoute.Biometric) {

        composable<ScreensRoute.Biometric> {
            BiometricScreen(viewModel = hiltViewModel())
        }
        composable<ScreensRoute.Main> {
            HomeScreen()
        }
        composable<ScreensRoute.ModifyNote> { backStackEntry ->
            val route = backStackEntry.toRoute<ScreensRoute.ModifyNote>()
            ModifyNoteScreen(
                viewModel = hiltViewModel(),
                noteId = route.noteId,
                searchText = route.searchText,
            )
        }
        composable<ScreensRoute.NoteRecordings> { backStackEntry ->
            val route = backStackEntry.toRoute<ScreensRoute.NoteRecordings>()
            NoteRecordingsScreen(
                noteId = route.noteId,
                startRecording = route.startRecording,
                highlightUuid = route.highlightUuid,
            )
        }
        composable<ScreensRoute.Search> {
            SearchScreen(viewModel = hiltViewModel())
        }
        composable<ScreensRoute.Backup> {
            BackupScreen(viewModel = hiltViewModel())
        }
        composable<ScreensRoute.AppLock> {
            AppLockScreen()
        }
        composable<ScreensRoute.Settings> {
            SettingsScreen()
        }
    }
}

@Serializable
sealed class ScreensRoute {
    @Serializable
    data object Biometric : ScreensRoute()
    @Serializable
    data object Main : ScreensRoute()
    @Serializable
    data class ModifyNote(
        val noteId: Int = Consts.NO_ID,
        val searchText: String = ""
    ) : ScreensRoute()
    @Serializable
    data class NoteRecordings(
        val noteId: Int,
        val startRecording: Boolean = false,
        val highlightUuid: String = "",
    ) : ScreensRoute()
    @Serializable
    data object Search : ScreensRoute()
    @Serializable
    data object Backup : ScreensRoute()
    @Serializable
    data object AppLock : ScreensRoute()
    @Serializable
    data object Settings : ScreensRoute()
}
