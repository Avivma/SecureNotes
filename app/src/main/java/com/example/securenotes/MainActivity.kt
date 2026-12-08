package com.example.securenotes

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.navigation.compose.rememberNavController
import com.example.securenotes.core.utils.L
import com.example.securenotes.features.biometric.utils.AppStateTracker
import com.example.securenotes.navigation.ActivityNavigationViewModel
import com.example.securenotes.navigation.AppNavGraph
import com.example.securenotes.navigation.HomeTab
import com.example.securenotes.shared.ui.locals.LocalNavigationViewModel
import com.example.securenotes.shared.ui.messagehandler.ToastHandler
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    private val navigationViewModel: ActivityNavigationViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        // When Android closed the app in the background and it is opened again, the screen that was
        // open is not brought back: that would put the user behind the entrance without the
        // fingerprint or the pattern. The app starts at the entrance instead. (Turning the phone
        // happens in the same process, and there everything is brought back as usual.)
        val isNewProcess = !AppStateTracker.hasStartedInThisProcess
        AppStateTracker.hasStartedInThisProcess = true
        super.onCreate(if (isNewProcess) null else savedInstanceState)

        if (savedInstanceState == null) takeTabToOpen(intent)

        setAppAsSecured()

        enableEdgeToEdge()

        L.i("SecureNotesMainActivity - onCreate")

        setContent {
            val navController = rememberNavController()
            val activityNavViewModel = navigationViewModel
            activityNavViewModel.setNavController(navController)

            DisposableEffect(activityNavViewModel) {
                val tracker = AppLifecycleTracker(activityNavViewModel)
                val lifecycle = ProcessLifecycleOwner.get().lifecycle
                lifecycle.addObserver(tracker)
                onDispose { lifecycle.removeObserver(tracker) }
            }

            LaunchedEffect(activityNavViewModel) {
                activityNavViewModel.message.collect { ToastHandler.toast(applicationContext, it) }
            }

            CompositionLocalProvider(LocalNavigationViewModel provides activityNavViewModel) {
                MaterialTheme {
                    AppNavGraph(navController = navController)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        takeTabToOpen(intent)
    }

    override fun onResume() {
        super.onResume()
        // By now it is decided whether coming back needs the fingerprint first.
        navigationViewModel.openRequestedTabIfUnlocked()
        // The same for what another app shared: it becomes a note only behind the entrance.
        navigationViewModel.openSharedIfUnlocked()
    }

    /** A reminder's notification asks for the Reminders tab. */
    private fun takeTabToOpen(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_OPEN_REMINDERS, false) != true) return
        intent.removeExtra(EXTRA_OPEN_REMINDERS)
        navigationViewModel.requestHomeTab(HomeTab.REMINDERS)
    }

    private fun setAppAsSecured() {
        if (BuildConfig.DEBUG) return
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )
    }

    companion object {
        /** Intent extra: `true` to show the Reminders tab once the app is unlocked. */
        const val EXTRA_OPEN_REMINDERS = "openReminders"
    }
}
