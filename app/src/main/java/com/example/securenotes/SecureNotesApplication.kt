package com.example.securenotes

import android.app.Application
import com.example.securenotes.core.utils.L
import com.example.securenotes.features.reminder.domain.RescheduleRemindersUseCase
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class SecureNotesApplication : Application() {

    @Inject lateinit var rescheduleReminders: RescheduleRemindersUseCase

    override fun onCreate() {
        super.onCreate()
        setup()
    }

    private fun setup() {
        L.setup()
        // The phone drops scheduled reminders when the app is force-stopped or updated.
        CoroutineScope(Dispatchers.IO).launch {
            try {
                rescheduleReminders()
            } catch (e: Exception) {
                L.e("SecureNotesApplication - rescheduling reminders failed: ${e.message}")
            }
        }
    }
}
