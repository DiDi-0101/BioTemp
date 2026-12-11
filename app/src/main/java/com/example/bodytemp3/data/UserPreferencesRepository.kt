package com.example.bodytemp3.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.bodytemp3.nfc.BodyTempLocation
import com.example.bodytemp3.nfc.TemperatureUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.bioTempDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "biotemp_preferences"
)

data class UserPreferences(
    val unit: TemperatureUnit = TemperatureUnit.CELSIUS,
    val location: BodyTempLocation = BodyTempLocation.ARM,
    val autoSaveOnScan: Boolean = false
)

class UserPreferencesRepository(context: Context) {

    private val dataStore = context.applicationContext.bioTempDataStore

    private object Keys {
        val UNIT = stringPreferencesKey("temperature_unit")
        val LOCATION = stringPreferencesKey("patch_location")
        val AUTO_SAVE = booleanPreferencesKey("auto_save_on_scan")
    }

    val preferencesFlow: Flow<UserPreferences> = dataStore.data.map { prefs ->
        val unit = prefs[Keys.UNIT]
            ?.let { stored -> TemperatureUnit.entries.firstOrNull { it.name == stored } }
            ?: TemperatureUnit.CELSIUS
        val location = BodyTempLocation.fromNameOrDefault(prefs[Keys.LOCATION])
        val autoSave = prefs[Keys.AUTO_SAVE] ?: false
        UserPreferences(unit = unit, location = location, autoSaveOnScan = autoSave)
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
}
