package com.example.securenotes.features.share.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import com.example.securenotes.MainActivity
import com.example.securenotes.features.share.data.IncomingShareReader
import com.example.securenotes.features.share.domain.IncomingShares
import com.example.securenotes.shared.ui.messagehandler.ToastHandler
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlin.concurrent.thread

/**
 * Where another app's "Share" arrives. It shows nothing: it takes what was
 * shared, leaves it waiting, and opens the app. The app asks for the
 * fingerprint or the pattern as always, and only then the share becomes a note.
 */
@AndroidEntryPoint
class ShareReceiverActivity : ComponentActivity() {

    @Inject lateinit var reader: IncomingShareReader
    @Inject lateinit var incomingShares: IncomingShares

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Brought back by Android: the share was already taken the first time.
        if (savedInstanceState != null) {
            finish()
            return
        }
        val shared = intent
        thread(name = "incoming-share") {
            val share = runCatching { reader.read(shared) }.getOrNull()
            runOnUiThread {
                if (share == null) {
                    ToastHandler.toast(applicationContext, "Secure Notes can take a text or a sound file")
                } else {
                    incomingShares.put(share)
                    // If the app is open, its screen is brought forward, not made a second time.
                    startActivity(
                        Intent(this, MainActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT),
                    )
                }
                finish()
            }
        }
    }
}
