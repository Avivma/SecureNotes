package com.example.securenotes

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.navigation.compose.rememberNavController
import com.example.securenotes.core.utils.L
import com.example.securenotes.navigation.ActivityNavigationViewModel
import com.example.securenotes.navigation.AppNavGraph
import com.example.securenotes.shared.ui.locals.LocalNavigationViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setAppAsSecured()

        enableEdgeToEdge()

        L.i("SecureNotesMainActivity - onCreate")

        setContent {
            val navController = rememberNavController()
            val activityNavViewModel: ActivityNavigationViewModel = hiltViewModel()
            activityNavViewModel.setNavController(navController)

            DisposableEffect(activityNavViewModel) {
                val tracker = AppLifecycleTracker(activityNavViewModel)
                val lifecycle = ProcessLifecycleOwner.get().lifecycle
                lifecycle.addObserver(tracker)
                onDispose { lifecycle.removeObserver(tracker) }
            }

            CompositionLocalProvider(LocalNavigationViewModel provides activityNavViewModel) {
                MaterialTheme {
                    AppNavGraph(navController = navController)
                }
            }
        }
    }

    private fun setAppAsSecured() {
        if (BuildConfig.DEBUG) return
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )
    }
}
