package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.security.KeystoreCrypto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "moratabi_prefs")

data class SecuritySettings(
    val appLockEnabled: Boolean = false,
    val screenProtectionEnabled: Boolean = true,
    val lastBackupAtMillis: Long? = null
)

class AppPreferences(private val context: Context) {
    private val sealedSecurityKey = stringPreferencesKey("sealed_security_v1")
    private val lastSignedInUidKey = stringPreferencesKey("last_signed_in_uid_v1")
    // Legacy keys kept only for seamless one-way read migration
    private val legacyAppLockKey = booleanPreferencesKey("app_lock_enabled")
    private val legacyBackupAtKey = longPreferencesKey("last_backup_at")

    val securitySettings: Flow<SecuritySettings> = context.dataStore.data.map { prefs ->
        val sealed = prefs[sealedSecurityKey]
        if (!sealed.isNullOrBlank()) {
            val decrypted = runCatching { KeystoreCrypto.decryptString(sealed) }.getOrNull()
            if (decrypted != null) {
                parseSecurityJson(decrypted)
            } else {
                SecuritySettings(
                    appLockEnabled = prefs[legacyAppLockKey] ?: false,
                    screenProtectionEnabled = true,
                    lastBackupAtMillis = prefs[legacyBackupAtKey]
                )
            }
        } else {
            SecuritySettings(
                appLockEnabled = prefs[legacyAppLockKey] ?: false,
                screenProtectionEnabled = true,
                lastBackupAtMillis = prefs[legacyBackupAtKey]
            )
        }
    }

    val appLockEnabled: Flow<Boolean> = securitySettings.map { it.appLockEnabled }

    suspend fun isAppLockEnabledOnce(): Boolean = appLockEnabled.first()

    suspend fun getLastSignedInUidOnce(): String? =
        context.dataStore.data.first()[lastSignedInUidKey]?.takeIf { it.isNotBlank() }

    suspend fun setLastSignedInUid(uid: String) {
        context.dataStore.edit { prefs ->
            prefs[lastSignedInUidKey] = uid
        }
    }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        updateSecurity { it.copy(appLockEnabled = enabled) }
    }

    suspend fun setScreenProtectionEnabled(enabled: Boolean) {
        updateSecurity { it.copy(screenProtectionEnabled = enabled) }
    }

    suspend fun recordBackupTimestamp(timestampMillis: Long = System.currentTimeMillis()) {
        updateSecurity { it.copy(lastBackupAtMillis = timestampMillis) }
    }

    private suspend fun updateSecurity(transform: (SecuritySettings) -> SecuritySettings) {
        val current = securitySettings.first()
        val updated = transform(current)
        val json = JSONObject().apply {
            put("appLockEnabled", updated.appLockEnabled)
            put("screenProtectionEnabled", updated.screenProtectionEnabled)
            put("lastBackupAtMillis", updated.lastBackupAtMillis ?: JSONObject.NULL)
        }.toString()

        val sealed = runCatching { KeystoreCrypto.encryptString(json) }.getOrNull()
        context.dataStore.edit { prefs ->
            if (sealed != null) {
                prefs[sealedSecurityKey] = sealed
            }
            prefs[legacyAppLockKey] = updated.appLockEnabled
            if (updated.lastBackupAtMillis != null) {
                prefs[legacyBackupAtKey] = updated.lastBackupAtMillis
            }
        }
    }

    private fun parseSecurityJson(raw: String): SecuritySettings {
        return try {
            val obj = JSONObject(raw)
            SecuritySettings(
                appLockEnabled = obj.optBoolean("appLockEnabled", false),
                screenProtectionEnabled = obj.optBoolean("screenProtectionEnabled", true),
                lastBackupAtMillis = if (obj.isNull("lastBackupAtMillis")) null else obj.optLong("lastBackupAtMillis")
            )
        } catch (_: Exception) {
            SecuritySettings()
        }
    }
}
