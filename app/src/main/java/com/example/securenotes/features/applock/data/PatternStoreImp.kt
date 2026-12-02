package com.example.securenotes.features.applock.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import com.example.securenotes.features.applock.domain.Pattern
import com.example.securenotes.features.applock.domain.PatternStore
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The pattern is never kept. What is kept is a check value: an HMAC of the
 * pattern and a random salt, made with a key that lives in the Android
 * Keystore and cannot be taken out of the phone. A pattern has few
 * possibilities, so a plain hash could be guessed from a copy of the file;
 * without the key the check value says nothing.
 */
@Singleton
class PatternStoreImp @Inject constructor(
    @ApplicationContext context: Context,
) : PatternStore {

    private val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    override val hasPattern: Boolean
        get() = prefs.contains(KEY_CHECK) && prefs.contains(KEY_SALT)

    override fun save(pattern: Pattern) {
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val check = checkValue(pattern, salt)
        prefs.edit {
            putString(KEY_SALT, salt.encoded())
            putString(KEY_CHECK, check.encoded())
        }
    }

    override fun matches(pattern: Pattern): Boolean {
        val salt = prefs.getString(KEY_SALT, null)?.decoded() ?: return false
        val check = prefs.getString(KEY_CHECK, null)?.decoded() ?: return false
        return try {
            // Compared in the same time whether it is right or wrong.
            MessageDigest.isEqual(check, checkValue(pattern, salt))
        } catch (e: Exception) {
            // The key is gone (the phone's lock was reset, a restore): the pattern cannot be checked any more.
            false
        }
    }

    override fun clear() {
        prefs.edit {
            remove(KEY_SALT)
            remove(KEY_CHECK)
        }
    }

    override var failures: Int
        get() = prefs.getInt(KEY_FAILURES, 0)
        // Written at once: closing the app right after a wrong try must not lose the count.
        set(value) {
            prefs.edit(commit = true) { putInt(KEY_FAILURES, value) }
        }

    override var lockedUntil: Long
        get() = prefs.getLong(KEY_LOCKED_UNTIL, 0L)
        set(value) {
            prefs.edit(commit = true) { putLong(KEY_LOCKED_UNTIL, value) }
        }

    private fun checkValue(pattern: Pattern, salt: ByteArray): ByteArray {
        val mac = Mac.getInstance(ALGORITHM)
        mac.init(key())
        mac.update(salt)
        return mac.doFinal(pattern.map { it.toByte() }.toByteArray())
    }

    private fun key(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, KEYSTORE)
        generator.init(KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_SIGN).build())
        return generator.generateKey()
    }

    private fun ByteArray.encoded(): String = Base64.encodeToString(this, Base64.NO_WRAP)
    private fun String.decoded(): ByteArray = Base64.decode(this, Base64.NO_WRAP)

    private companion object {
        const val FILE = "app_lock"
        const val KEY_SALT = "pattern_salt"
        const val KEY_CHECK = "pattern_check"
        const val KEY_FAILURES = "pattern_failures"
        const val KEY_LOCKED_UNTIL = "pattern_locked_until"
        const val KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "securenotes_pattern_key"
        const val ALGORITHM = "HmacSHA256"
        const val SALT_BYTES = 16
    }
}
