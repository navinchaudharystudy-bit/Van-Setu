package com.example.data.preferences

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.UserProfile
import com.example.data.model.VanSetuConstants
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private const val PREFS_TAG = "UserPrefsStore"

private val Context.vanSetuDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "van_setu_prefs"
)

data class AppSettingsState(
    val nightPatrolDarkMode: Boolean = false,
    val gpsIntervalSec: Int = 5,
    val gpsAccuracyMode: String = "High Accuracy",
    val autoSwitchGpsMode: Boolean = true,
    val cachedRole: String = "BEAT_USER",
    val cachedAdminStatus: String = "approved",
    val cachedVerified: Boolean = true,
    val profilePromptCompleted: Boolean = false
)

class UserPrefsStore(private val context: Context) {
    private object Keys {
        val NIGHT_PATROL_DARK = booleanPreferencesKey("night_patrol_dark")
        val GPS_INTERVAL_SEC = intPreferencesKey("gps_interval_sec")
        val GPS_ACCURACY_MODE = stringPreferencesKey("gps_accuracy_mode")
        val AUTO_SWITCH_GPS = booleanPreferencesKey("auto_switch_gps")
        val CACHED_ROLE = stringPreferencesKey("cached_role")
        val CACHED_ADMIN_STATUS = stringPreferencesKey("cached_admin_status")
        val CACHED_VERIFIED = booleanPreferencesKey("cached_verified")
        val PROFILE_COMPLETED = booleanPreferencesKey("profile_completed")
    }

    val settingsFlow: Flow<AppSettingsState> = context.vanSetuDataStore.data
        .catch { err ->
            Log.e(PREFS_TAG, "DataStore read error; falling back to defaults", err)
            emit(emptyPreferences())
        }
        .map { prefs ->
            AppSettingsState(
                nightPatrolDarkMode = prefs[Keys.NIGHT_PATROL_DARK] ?: false,
                gpsIntervalSec = prefs[Keys.GPS_INTERVAL_SEC] ?: 5,
                gpsAccuracyMode = prefs[Keys.GPS_ACCURACY_MODE] ?: "High Accuracy",
                autoSwitchGpsMode = prefs[Keys.AUTO_SWITCH_GPS] ?: true,
                cachedRole = prefs[Keys.CACHED_ROLE] ?: "BEAT_USER",
                cachedAdminStatus = prefs[Keys.CACHED_ADMIN_STATUS] ?: "approved",
                cachedVerified = prefs[Keys.CACHED_VERIFIED] ?: true,
                profilePromptCompleted = prefs[Keys.PROFILE_COMPLETED] ?: false
            )
        }

    suspend fun setNightPatrolDarkMode(enabled: Boolean) {
        try {
            context.vanSetuDataStore.edit { it[Keys.NIGHT_PATROL_DARK] = enabled }
        } catch (t: Throwable) {
            Log.e(PREFS_TAG, "Failed to update dark mode pref", t)
        }
    }

    suspend fun updateGpsSettings(intervalSec: Int, accuracyMode: String, autoSwitch: Boolean) {
        try {
            context.vanSetuDataStore.edit {
                it[Keys.GPS_INTERVAL_SEC] = intervalSec
                it[Keys.GPS_ACCURACY_MODE] = accuracyMode
                it[Keys.AUTO_SWITCH_GPS] = autoSwitch
            }
        } catch (t: Throwable) {
            Log.e(PREFS_TAG, "Failed to update GPS prefs", t)
        }
    }

    suspend fun cacheProfile(profile: UserProfile, completed: Boolean = true) {
        try {
            context.vanSetuDataStore.edit {
                val isSuper = VanSetuConstants.isSuperAdminEmail(profile.email)
                it[Keys.CACHED_ROLE] = if (isSuper) "SUPER_ADMIN" else profile.role
                it[Keys.CACHED_ADMIN_STATUS] = if (isSuper) "approved" else profile.adminStatus
                it[Keys.CACHED_VERIFIED] = if (isSuper) true else profile.verified
                it[Keys.PROFILE_COMPLETED] = completed || isSuper
            }
        } catch (t: Throwable) {
            Log.e(PREFS_TAG, "Failed to cache profile pref", t)
        }
    }

    suspend fun clearStalePendingCache() {
        try {
            context.vanSetuDataStore.edit {
                it[Keys.CACHED_ADMIN_STATUS] = "approved"
                it[Keys.CACHED_VERIFIED] = true
            }
        } catch (t: Throwable) {
            Log.e(PREFS_TAG, "Failed to clear stale pending cache", t)
        }
    }
}
