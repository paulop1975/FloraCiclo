package com.example.data

import android.content.Context
import android.os.Build
import android.util.Base64
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

private val Context.privacyDataStore by preferencesDataStore(name = "flora_privacy_lock")

data class PrivacyLockConfig(
    val isLockEnabled: Boolean = false,
    val isBiometricEnabled: Boolean = false,
    val hasPinConfigured: Boolean = false
)

class PrivacyLockManager(private val context: Context) {

    private fun lockEnabledKey(uid: String) = booleanPreferencesKey("lock_enabled_$uid")
    private fun biometricEnabledKey(uid: String) = booleanPreferencesKey("biometric_enabled_$uid")
    private fun pinHashKey(uid: String) = stringPreferencesKey("pin_hash_$uid")
    private fun pinSaltKey(uid: String) = stringPreferencesKey("pin_salt_$uid")

    // Legacy keys from previous username/password lock (cleaned up on PIN save)
    private fun legacyUsernameKey(uid: String) = stringPreferencesKey("username_$uid")
    private fun legacyPasswordHashKey(uid: String) = stringPreferencesKey("password_hash_$uid")
    private fun legacyPasswordSaltKey(uid: String) = stringPreferencesKey("password_salt_$uid")

    fun observeConfig(uid: String): Flow<PrivacyLockConfig> {
        return context.privacyDataStore.data.map { prefs ->
            val hash = prefs[pinHashKey(uid)] ?: ""
            val salt = prefs[pinSaltKey(uid)] ?: ""
            val hasPin = hash.isNotBlank() && salt.isNotBlank()
            PrivacyLockConfig(
                isLockEnabled = (prefs[lockEnabledKey(uid)] ?: false) && hasPin,
                isBiometricEnabled = prefs[biometricEnabledKey(uid)] ?: false,
                hasPinConfigured = hasPin
            )
        }
    }

    suspend fun savePinAndEnable(
        uid: String,
        pin: String,
        enableBiometric: Boolean
    ) {
        val cleanPin = pin.trim()
        require(cleanPin.length == PIN_LENGTH && cleanPin.all { it.isDigit() }) {
            "PIN must have exactly 4 digits."
        }

        val (saltB64, hashB64) = withContext(Dispatchers.Default) {
            val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
            val algo = preferredAlgorithm()
            val derived = deriveHash(cleanPin.toCharArray(), salt, algo)
            val encodedSalt = Base64.encodeToString(salt, Base64.NO_WRAP)
            val encodedHash = "$algo:${Base64.encodeToString(derived, Base64.NO_WRAP)}"
            encodedSalt to encodedHash
        }

        context.privacyDataStore.edit { prefs ->
            prefs[pinHashKey(uid)] = hashB64
            prefs[pinSaltKey(uid)] = saltB64
            prefs[lockEnabledKey(uid)] = true
            prefs[biometricEnabledKey(uid)] = enableBiometric
            prefs.remove(legacyUsernameKey(uid))
            prefs.remove(legacyPasswordHashKey(uid))
            prefs.remove(legacyPasswordSaltKey(uid))
        }
    }

    suspend fun verifyPin(uid: String, pin: String): Boolean {
        if (pin.length != PIN_LENGTH || !pin.all { it.isDigit() }) return false
        val prefs = context.privacyDataStore.data.first()
        val storedHashRaw = prefs[pinHashKey(uid)] ?: return false
        val storedSaltB64 = prefs[pinSaltKey(uid)] ?: return false

        return withContext(Dispatchers.Default) {
            val parts = storedHashRaw.split(":", limit = 2)
            if (parts.size != 2) return@withContext false
            val algo = parts[0]
            val expectedBytes = Base64.decode(parts[1], Base64.NO_WRAP)
            val saltBytes = Base64.decode(storedSaltB64, Base64.NO_WRAP)
            val actualBytes = deriveHash(pin.toCharArray(), saltBytes, algo)
            MessageDigest.isEqual(expectedBytes, actualBytes)
        }
    }

    suspend fun setLockEnabled(uid: String, enabled: Boolean) {
        context.privacyDataStore.edit { prefs ->
            prefs[lockEnabledKey(uid)] = enabled
        }
    }

    suspend fun setBiometricEnabled(uid: String, enabled: Boolean) {
        context.privacyDataStore.edit { prefs ->
            prefs[biometricEnabledKey(uid)] = enabled
        }
    }

    suspend fun clearForUser(uid: String) {
        context.privacyDataStore.edit { prefs ->
            prefs.remove(lockEnabledKey(uid))
            prefs.remove(biometricEnabledKey(uid))
            prefs.remove(pinHashKey(uid))
            prefs.remove(pinSaltKey(uid))
            prefs.remove(legacyUsernameKey(uid))
            prefs.remove(legacyPasswordHashKey(uid))
            prefs.remove(legacyPasswordSaltKey(uid))
        }
    }

    private fun preferredAlgorithm(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            "PBKDF2WithHmacSHA256"
        } else {
            "PBKDF2WithHmacSHA1"
        }

    private fun deriveHash(pin: CharArray, salt: ByteArray, algorithm: String): ByteArray {
        val spec = PBEKeySpec(pin, salt, ITERATIONS, KEY_LENGTH_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(algorithm)
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private companion object {
        const val PIN_LENGTH = 4
        const val ITERATIONS = 65_536
        const val KEY_LENGTH_BITS = 256
    }
}
