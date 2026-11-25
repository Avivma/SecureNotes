package com.example.securenotes

import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.example.securenotes.features.biometric.utils.AppStateTracker
import com.example.securenotes.navigation.ActivityNavigationViewModel
import com.example.securenotes.navigation.Navigation
import java.util.concurrent.TimeUnit

class AppLifecycleTracker(
    private val navigationViewModel: ActivityNavigationViewModel
) : DefaultLifecycleObserver {

    override fun onStop(owner: LifecycleOwner) {
        AppStateTracker.lastBackgroundTimestamp = System.currentTimeMillis()
    }

    override fun onStart(owner: LifecycleOwner) {
        if (hasTimePassed(1) && !AppStateTracker.isLockPaused) {
            navigationViewModel.navigateTo(Navigation.ToBiometric)
        }
    }

    private fun hasTimePassed(minutes: Int): Boolean {
        val now = System.currentTimeMillis()
        val last = AppStateTracker.lastBackgroundTimestamp
        return last != null && now - last > TimeUnit.MINUTES.toMillis(minutes.toLong())
    }
}
