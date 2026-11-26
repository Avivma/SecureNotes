package com.example.securenotes.features.backup.domain.repository

/** What the backup needs to know about the phone's internet connection. */
interface ConnectionInfo {
    /** True when using the connection may cost the user money (mobile data, a paid hotspot). */
    fun isMetered(): Boolean
}
