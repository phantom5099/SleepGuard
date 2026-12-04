package com.sleepguard.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "sleep_guard_config")

class ConfigRepository(private val context: Context) {

    private object Keys {
        val IS_ENABLED = booleanPreferencesKey("is_enabled")
        val TRIGGER_START = intPreferencesKey("trigger_start_minute")
        val TRIGGER_END = intPreferencesKey("trigger_end_minute")
        val LOCK_START = intPreferencesKey("lock_start_minute")
        val LOCK_END = intPreferencesKey("lock_end_minute")
        val TARGET_PACKAGES = stringSetPreferencesKey("target_packages")
        val COOLDOWN_RESET_MINUTES = intPreferencesKey("cooldown_reset_minutes")
        val MAX_POPUP_COUNT = intPreferencesKey("max_popup_count")
    }

    val configFlow: Flow<GuardConfig> = context.dataStore.data.map { prefs ->
        GuardConfig(
            isEnabled = prefs[Keys.IS_ENABLED] ?: false,
            triggerStartMinute = prefs[Keys.TRIGGER_START] ?: (2 * 60),
            triggerEndMinute = prefs[Keys.TRIGGER_END] ?: (7 * 60),
            lockStartMinute = prefs[Keys.LOCK_START] ?: 0,
            lockEndMinute = prefs[Keys.LOCK_END] ?: (9 * 60),
            targetPackages = prefs[Keys.TARGET_PACKAGES] ?: emptySet(),
            cooldownResetMinutes = prefs[Keys.COOLDOWN_RESET_MINUTES] ?: 5,
            maxPopupCount = prefs[Keys.MAX_POPUP_COUNT] ?: 6
        )
    }

    suspend fun getCurrentConfig(): GuardConfig = configFlow.first()

    suspend fun setEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.IS_ENABLED] = enabled }
    }

    suspend fun updateTriggerWindow(startMinute: Int, endMinute: Int) {
        context.dataStore.edit {
            it[Keys.TRIGGER_START] = startMinute.coerceIn(0, 1439)
            it[Keys.TRIGGER_END] = endMinute.coerceIn(0, 1439)
        }
    }

    suspend fun updateLockWindow(startMinute: Int, endMinute: Int) {
        context.dataStore.edit {
            it[Keys.LOCK_START] = startMinute.coerceIn(0, 1439)
            it[Keys.LOCK_END] = endMinute.coerceIn(0, 1439)
        }
    }

    suspend fun setPackageMonitored(packageName: String, monitored: Boolean) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.TARGET_PACKAGES]?.toMutableSet() ?: mutableSetOf()
            if (monitored) current.add(packageName) else current.remove(packageName)
            prefs[Keys.TARGET_PACKAGES] = current
        }
    }

    suspend fun updateCooldownResetMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.COOLDOWN_RESET_MINUTES] = minutes.coerceIn(1, 30) }
    }

    suspend fun updateMaxPopupCount(count: Int) {
        context.dataStore.edit { it[Keys.MAX_POPUP_COUNT] = count.coerceIn(2, 10) }
    }
}
