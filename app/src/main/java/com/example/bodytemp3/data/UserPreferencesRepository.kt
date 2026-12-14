package com.example.bodytemp3.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.bodytemp3.nfc.BodyTempLocation
import com.example.bodytemp3.nfc.TemperatureUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.bioTempDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "biotemp_preferences"
)

data class ReminderSchedule(
    val enabled: Boolean = false,
    val morningMinutes: Int = 8 * 60,     // 08:00
    val afternoonMinutes: Int = 14 * 60,  // 14:00
    val eveningMinutes: Int = 20 * 60     // 20:00
)

data class UserPreferences(
    val unit: TemperatureUnit = TemperatureUnit.CELSIUS,
    val location: BodyTempLocation = BodyTempLocation.ARM,
    val autoSaveOnScan: Boolean = false,
    val basalTrackingEnabled: Boolean = false,
    val reminderSchedule: ReminderSchedule = ReminderSchedule()
)

class UserPreferencesRepository(context: Context) {

    private val dataStore = context.applicationContext.bioTempDataStore

    private object Keys {
        val UNIT = stringPreferencesKey("temperature_unit")
        val LOCATION = stringPreferencesKey("patch_location")
        val AUTO_SAVE = booleanPreferencesKey("auto_save_on_scan")
        val BASAL_ENABLED = booleanPreferencesKey("basal_tracking_enabled")
        val REMINDERS_ENABLED = booleanPreferencesKey("reminders_enabled")
        val MORNING_REMINDER_MIN = intPreferencesKey("morning_reminder_min")
        val AFTERNOON_REMINDER_MIN = intPreferencesKey("afternoon_reminder_min")
        val EVENING_REMINDER_MIN = intPreferencesKey("evening_reminder_min")
    }

    val preferencesFlow: Flow<UserPreferences> = dataStore.data.map { prefs ->
        val unit = prefs[Keys.UNIT]
            ?.let { stored -> TemperatureUnit.entries.firstOrNull { it.name == stored } }
            ?: TemperatureUnit.CELSIUS
        val location = BodyTempLocation.fromNameOrDefault(prefs[Keys.LOCATION])
        val autoSave = prefs[Keys.AUTO_SAVE] ?: false
        val basalEnabled = prefs[Keys.BASAL_ENABLED] ?: false
        val schedule = ReminderSchedule(
            enabled = prefs[Keys.REMINDERS_ENABLED] ?: false,
            morningMinutes = prefs[Keys.MORNING_REMINDER_MIN] ?: (8 * 60),
            afternoonMinutes = prefs[Keys.AFTERNOON_REMINDER_MIN] ?: (14 * 60),
            eveningMinutes = prefs[Keys.EVENING_REMINDER_MIN] ?: (20 * 60)
        )
        UserPreferences(
            unit = unit,
            location = location,
            autoSaveOnScan = autoSave,
            basalTrackingEnabled = basalEnabled,
            reminderSchedule = schedule
        )
    }

    suspend fun setUnit(unit: TemperatureUnit) {
        dataStore.edit { it[Keys.UNIT] = unit.name }
    }

    suspend fun setLocation(location: BodyTempLocation) {
        dataStore.edit { it[Keys.LOCATION] = location.name }
    }

    suspend fun setAutoSaveOnScan(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTO_SAVE] = enabled }
    }

    suspend fun setBasalTrackingEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.BASAL_ENABLED] = enabled }
    }

    suspend fun setRemindersEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.REMINDERS_ENABLED] = enabled }
    }

    suspend fun setReminderTime(slot: Int, minutesFromMidnight: Int) {
        val clamped = minutesFromMidnight.coerceIn(0, 23 * 60 + 59)
        dataStore.edit { prefs ->
            when (slot) {
                0 -> prefs[Keys.MORNING_REMINDER_MIN] = clamped
                1 -> prefs[Keys.AFTERNOON_REMINDER_MIN] = clamped
                else -> prefs[Keys.EVENING_REMINDER_MIN] = clamped
            }
        }
    }
}
