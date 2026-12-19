package com.kerala.roadguard.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.kerala.roadguard.radar.AlertRadiusMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.radarPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "roadguard_settings"
)

data class RadarSettings(
    val alertRadiusMode: AlertRadiusMode = AlertRadiusMode.SPEED_SCALED,
    val autoArmOnAndroidAuto: Boolean = true,
    val isMuted: Boolean = false,
    val updateNotificationsEnabled: Boolean = true,
    val lastNotifiedUpdateTag: String? = null
)

class RadarPreferences(private val context: Context) {
    val settings: Flow<RadarSettings> = context.radarPreferencesDataStore.data.map { prefs ->
        RadarSettings(
            alertRadiusMode = AlertRadiusMode.fromStorageKey(prefs[KEY_ALERT_RADIUS_MODE]),
            autoArmOnAndroidAuto = prefs[KEY_AUTO_ARM_ANDROID_AUTO] ?: true,
            isMuted = prefs[KEY_IS_MUTED] ?: false,
            updateNotificationsEnabled = prefs[KEY_UPDATE_NOTIFICATIONS] ?: true,
            lastNotifiedUpdateTag = prefs[KEY_LAST_NOTIFIED_UPDATE_TAG]
        )
    }

    suspend fun setAlertRadiusMode(mode: AlertRadiusMode) {
        context.radarPreferencesDataStore.edit { prefs ->
            prefs[KEY_ALERT_RADIUS_MODE] = mode.storageKey
        }
    }

    suspend fun setAutoArmOnAndroidAuto(enabled: Boolean) {
        context.radarPreferencesDataStore.edit { prefs ->
            prefs[KEY_AUTO_ARM_ANDROID_AUTO] = enabled
        }
    }

    suspend fun setMuted(muted: Boolean) {
        context.radarPreferencesDataStore.edit { prefs ->
            prefs[KEY_IS_MUTED] = muted
        }
    }

    suspend fun setUpdateNotificationsEnabled(enabled: Boolean) {
        context.radarPreferencesDataStore.edit { prefs ->
            prefs[KEY_UPDATE_NOTIFICATIONS] = enabled
        }
    }

    suspend fun setLastNotifiedUpdateTag(tagName: String) {
        context.radarPreferencesDataStore.edit { prefs ->
            prefs[KEY_LAST_NOTIFIED_UPDATE_TAG] = tagName
        }
    }

    companion object {
        private val KEY_ALERT_RADIUS_MODE = stringPreferencesKey("alert_radius_mode")
        private val KEY_AUTO_ARM_ANDROID_AUTO = booleanPreferencesKey("auto_arm_android_auto")
        private val KEY_IS_MUTED = booleanPreferencesKey("is_muted")
        private val KEY_UPDATE_NOTIFICATIONS = booleanPreferencesKey("update_notifications_enabled")
        private val KEY_LAST_NOTIFIED_UPDATE_TAG = stringPreferencesKey("last_notified_update_tag")
    }
}
