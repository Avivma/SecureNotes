package com.example.securenotes.features.transcript.data

import com.example.securenotes.BuildConfig
import com.example.securenotes.features.transcript.domain.AiKeyStore
import javax.inject.Inject

/**
 * The key the app was built with (from `gemini-api-key.txt`, which is not in
 * git). Everyone who uses this build shares that key's quota, and the key can
 * be dug out of the app file, so this suits a build for the developer's own
 * phone, not one that is handed out.
 */
class BuiltInAiKeyStore @Inject constructor() : AiKeyStore {
    override fun key(): String? = BuildConfig.GEMINI_API_KEY.takeIf(String::isNotBlank)
}
