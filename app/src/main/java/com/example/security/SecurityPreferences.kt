package com.example.security

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.vaultDataStore: DataStore<Preferences> by preferencesDataStore(name = "vault_security_prefs")

data class SecuritySettingsState(
    val pinEnabled: Boolean = false,
    val biometricEnabled: Boolean = false,
    val autoLockTimeoutSeconds: Int = 60,
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val notificationsEnabled: Boolean = true
)

class SecurityPreferences(context: Context) {
    private val dataStore = context.applicationContext.vaultDataStore

    private fun pinHashKey(uid: String) = stringPreferencesKey("pin_hash_$uid")
    private fun pinSaltKey(uid: String) = stringPreferencesKey("pin_salt_$uid")
    private fun pinEnabledKey(uid: String) = booleanPreferencesKey("pin_enabled_$uid")
    private fun biometricKey(uid: String) = booleanPreferencesKey("biometric_enabled_$uid")
    private fun autoLockKey(uid: String) = intPreferencesKey("auto_lock_sec_$uid")
    private fun themeKey(uid: String) = stringPreferencesKey("theme_mode_$uid")
    private fun notificationsKey(uid: String) = booleanPreferencesKey("notifications_$uid")
    private fun lastBackgroundKey(uid: String) = longPreferencesKey("last_bg_ms_$uid")

    fun observeSettings(uid: String): Flow<SecuritySettingsState> =
        dataStore.data.map { prefs ->
            SecuritySettingsState(
                pinEnabled = prefs[pinEnabledKey(uid)] ?: false,
                biometricEnabled = prefs[biometricKey(uid)] ?: false,
                autoLockTimeoutSeconds = prefs[autoLockKey(uid)] ?: 60,
                themePreference = ThemePreference.fromRaw(prefs[themeKey(uid)]),
                notificationsEnabled = prefs[notificationsKey(uid)] ?: true
            )
        }

    suspend fun setPin(uid: String, pin: String, crypto: VaultCryptoManager) {
        val salt = crypto.generateSaltBase64()
        val hash = crypto.hashPin(pin, salt)
        dataStore.edit { prefs ->
            prefs[pinSaltKey(uid)] = salt
            prefs[pinHashKey(uid)] = hash
            prefs[pinEnabledKey(uid)] = true
        }
    }

    suspend fun verifyPin(uid: String, pin: String, crypto: VaultCryptoManager): Boolean {
        val prefs = dataStore.data.first()
        val salt = prefs[pinSaltKey(uid)] ?: return false
        val hash = prefs[pinHashKey(uid)] ?: return false
        return crypto.verifyPin(pin, salt, hash)
    }

    suspend fun disablePin(uid: String) {
        dataStore.edit { prefs ->
            prefs.remove(pinSaltKey(uid))
            prefs.remove(pinHashKey(uid))
            prefs[pinEnabledKey(uid)] = false
            prefs[biometricKey(uid)] = false
        }
    }

    suspend fun setBiometricEnabled(uid: String, enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[biometricKey(uid)] = enabled
        }
    }

    suspend fun setAutoLockTimeout(uid: String, seconds: Int) {
        dataStore.edit { prefs ->
            prefs[autoLockKey(uid)] = seconds
        }
    }

    suspend fun setThemePreference(uid: String, theme: ThemePreference) {
        dataStore.edit { prefs ->
            prefs[themeKey(uid)] = theme.name
        }
    }

    suspend fun setNotificationsEnabled(uid: String, enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[notificationsKey(uid)] = enabled
        }
    }

    suspend fun recordBackgroundTimestamp(uid: String, timestampMs: Long) {
        dataStore.edit { prefs ->
            prefs[lastBackgroundKey(uid)] = timestampMs
        }
    }

    suspend fun shouldLockAfterResume(uid: String, nowMs: Long): Boolean {
        val prefs = dataStore.data.first()
        val pinEnabled = prefs[pinEnabledKey(uid)] ?: false
        val biometricEnabled = prefs[biometricKey(uid)] ?: false
        if (!pinEnabled && !biometricEnabled) return false

        val timeoutSec = prefs[autoLockKey(uid)] ?: 60
        if (timeoutSec < 0) return false // Never auto-lock
        val lastBg = prefs[lastBackgroundKey(uid)] ?: return false
        if (lastBg == 0L) return false
        return (nowMs - lastBg) >= timeoutSec * 1000L
    }

    suspend fun clearAllForUser(uid: String) {
        dataStore.edit { prefs ->
            prefs.remove(pinHashKey(uid))
            prefs.remove(pinSaltKey(uid))
            prefs.remove(pinEnabledKey(uid))
            prefs.remove(biometricKey(uid))
            prefs.remove(autoLockKey(uid))
            prefs.remove(themeKey(uid))
            prefs.remove(notificationsKey(uid))
            prefs.remove(lastBackgroundKey(uid))
        }
    }
}
