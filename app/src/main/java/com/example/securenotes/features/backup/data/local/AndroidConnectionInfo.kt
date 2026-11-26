package com.example.securenotes.features.backup.data.local

import android.content.Context
import android.net.ConnectivityManager
import com.example.securenotes.features.backup.domain.repository.ConnectionInfo
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class AndroidConnectionInfo @Inject constructor(
    @ApplicationContext private val context: Context,
) : ConnectionInfo {

    override fun isMetered(): Boolean {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        return manager.isActiveNetworkMetered
    }
}
