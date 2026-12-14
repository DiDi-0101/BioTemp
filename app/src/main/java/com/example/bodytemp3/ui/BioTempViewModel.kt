package com.example.bodytemp3.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.bodytemp3.analytics.WellnessAnalytics
import com.example.bodytemp3.analytics.WellnessSnapshot
import com.example.bodytemp3.data.BioTempDatabase
import com.example.bodytemp3.data.ReminderSchedule
import com.example.bodytemp3.data.SymptomTag
import com.example.bodytemp3.data.TemperatureRecord
import com.example.bodytemp3.data.UserPreferences
import com.example.bodytemp3.data.UserPreferencesRepository
import com.example.bodytemp3.export.ReportExporter
import com.example.bodytemp3.nfc.BodyTempEstimator
import com.example.bodytemp3.nfc.BodyTempLocation
import com.example.bodytemp3.nfc.Ntag5SensorState
import com.example.bodytemp3.nfc.TemperatureUnit
import com.example.bodytemp3.reminders.ReminderScheduler
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class HistoryRange(val label: String, val durationMillis: Long?) {
    HOURS_24("24H", 24L * 60L * 60L * 1000L),
    DAYS_7("7D", 7L * 24L * 60L * 60L * 1000L),
    DAYS_30("30D", 30L * 24L * 60L * 60L * 1000L),
    ALL("All", null)
}

data class TemperatureStats(
    val minCelsius: Float,
    val avgCelsius: Float,
    val maxCelsius: Float,
    val count: Int
)

data class BioTempUiState(
    val sensorState: Ntag5SensorState = Ntag5SensorState.WaitingForTag,
    val unit: TemperatureUnit = TemperatureUnit.CELSIUS,
    val location: BodyTempLocation = BodyTempLocation.ARM,
    val autoSaveOnScan: Boolean = false,
    val basalTrackingEnabled: Boolean = false,
    val reminderSchedule: ReminderSchedule = ReminderSchedule(),
    val allRecordsDesc: List<TemperatureRecord> = emptyList(),
    val filteredRecordsAsc: List<TemperatureRecord> = emptyList(),
    val filteredRecordsDesc: List<TemperatureRecord> = emptyList(),
    val selectedRange: HistoryRange = HistoryRange.DAYS_7,
    val stats: TemperatureStats? = null,
    val wellness: WellnessSnapshot = WellnessAnalytics.analyze(emptyList())
) {
    val activeSkinTempCelsius: Float?
        get() = when (val state = sensorState) {
            is Ntag5SensorState.Reading -> state.skinTempCelsius
            is Ntag5SensorState.TagRemoved -> state.lastSkinTempCelsius
            else -> null
        }

    val activeBodyTempCelsius: Float?
        get() = activeSkinTempCelsius?.let { BodyTempEstimator.estimate(it, location) }

    val activeTagId: String?
        get() = when (val state = sensorState) {
            is Ntag5SensorState.Reading -> state.tagId
            is Ntag5SensorState.TagRemoved -> state.lastTagId
            is Ntag5SensorState.NotASensor -> state.tagId.ifEmpty { null }
            is Ntag5SensorState.NoPower -> state.tagId
            is Ntag5SensorState.NoValue -> state.tagId
            else -> null
        }

    val activeTimestampMillis: Long?
        get() = when (val state = sensorState) {
            is Ntag5SensorState.Reading -> state.timestampMillis
            is Ntag5SensorState.TagRemoved -> state.lastTimestampMillis
            else -> null
        }
}

sealed interface BioTempUiEvent {
    data class ShowMessage(val message: String) : BioTempUiEvent
}

class BioTempViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val dao = BioTempDatabase.getInstance(application).temperatureRecordDao()
    private val preferencesRepo = UserPreferencesRepository(application)

    private val sensorStateFlow = MutableStateFlow<Ntag5SensorState>(Ntag5SensorState.WaitingForTag)
    private val selectedRangeFlow = MutableStateFlow(HistoryRange.DAYS_7)

    private val _events = MutableSharedFlow<BioTempUiEvent>(extraBufferCapacity = 4)
    val events = _events.asSharedFlow()

    private var autoSavedCurrentTouch = false

    init {
        viewModelScope.launch {
            val prefs = preferencesRepo.preferencesFlow.first()
            if (prefs.reminderSchedule.enabled) {
                ReminderScheduler.applySchedule(appContext, prefs.reminderSchedule)
            }
        }
    }

    val uiState: StateFlow<BioTempUiState> = combine(
        sensorStateFlow,
        preferencesRepo.preferencesFlow,
        dao.observeAllDesc(),
        selectedRangeFlow
    ) { sensorState: Ntag5SensorState,
        prefs: UserPreferences,
        allDesc: List<TemperatureRecord>,
        range: HistoryRange ->

        val now = System.currentTimeMillis()
        val cutoff = range.durationMillis?.let { now - it }
        val filteredDesc = if (cutoff == null) {
            allDesc
        } else {
            allDesc.filter { it.timestampMillis >= cutoff }
        }
        val filteredAsc = filteredDesc.asReversed()
        val stats = if (filteredAsc.isNotEmpty()) {
            val temps = filteredAsc.map { it.bodyTempCelsius }
            TemperatureStats(
                minCelsius = temps.min(),
                avgCelsius = temps.average().toFloat(),
                maxCelsius = temps.max(),
                count = temps.size
            )
        } else {
            null
        }
        val wellness = WellnessAnalytics.analyze(allDesc, nowMillis = now)

        BioTempUiState(
            sensorState = sensorState,
            unit = prefs.unit,
            location = prefs.location,
            autoSaveOnScan = prefs.autoSaveOnScan,
            basalTrackingEnabled = prefs.basalTrackingEnabled,
            reminderSchedule = prefs.reminderSchedule,
            allRecordsDesc = allDesc,
            filteredRecordsAsc = filteredAsc,
            filteredRecordsDesc = filteredDesc,
            selectedRange = range,
            stats = stats,
            wellness = wellness
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BioTempUiState()
    )

    fun updateSensorState(newState: Ntag5SensorState) {
        val prevState = sensorStateFlow.value
        sensorStateFlow.value = newState

        if (newState !is Ntag5SensorState.Reading) {
            autoSavedCurrentTouch = false
        } else if (!autoSavedCurrentTouch && prevState !is Ntag5SensorState.Reading) {
            val current = uiState.value
            if (current.autoSaveOnScan) {
                autoSavedCurrentTouch = true
                val estimatedBody = BodyTempEstimator.estimate(newState.skinTempCelsius, current.location)
                saveReadingInternal(
                    skinCelsius = newState.skinTempCelsius,
                    bodyCelsius = estimatedBody,
                    location = current.location,
                    tagId = newState.tagId,
                    timestampMillis = newState.timestampMillis,
                    source = TemperatureRecord.SOURCE_NTAG5,
                    note = "",
                    tags = emptySet(),
                    isBasalMorning = false,
                    announce = "Auto-saved ${current.unit.format(estimatedBody)}"
                )
            }
        }
    }

    fun setUnit(unit: TemperatureUnit) {
        viewModelScope.launch {
            preferencesRepo.setUnit(unit)
        }
    }

    fun setLocation(location: BodyTempLocation) {
        viewModelScope.launch {
            preferencesRepo.setLocation(location)
        }
    }

    fun setAutoSaveOnScan(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepo.setAutoSaveOnScan(enabled)
        }
    }

    fun setBasalTrackingEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepo.setBasalTrackingEnabled(enabled)
        }
    }

    fun setRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepo.setRemindersEnabled(enabled)
            val updated = uiState.value.reminderSchedule.copy(enabled = enabled)
            ReminderScheduler.applySchedule(appContext, updated)
            _events.tryEmit(
                BioTempUiEvent.ShowMessage(
                    if (enabled) "3x daily reminders scheduled" else "Daily reminders turned off"
                )
            )
        }
    }

    fun setReminderTime(slotIndex: Int, minutesFromMidnight: Int) {
        viewModelScope.launch {
            preferencesRepo.setReminderTime(slotIndex, minutesFromMidnight)
            val current = uiState.value.reminderSchedule
            val updated = when (slotIndex) {
                0 -> current.copy(morningMinutes = minutesFromMidnight)
                1 -> current.copy(afternoonMinutes = minutesFromMidnight)
                else -> current.copy(eveningMinutes = minutesFromMidnight)
            }
            if (updated.enabled) {
                ReminderScheduler.applySchedule(appContext, updated)
            }
            val slotLabel = when (slotIndex) {
                0 -> "Morning"
                1 -> "Afternoon"
                else -> "Evening"
            }
            _events.tryEmit(
                BioTempUiEvent.ShowMessage("$slotLabel reminder set to ${ReminderScheduler.formatMinutes(minutesFromMidnight)}")
            )
        }
    }

    fun setHistoryRange(range: HistoryRange) {
        selectedRangeFlow.value = range
    }

    fun saveCurrentSensorReading(
        note: String = "",
        tags: Set<SymptomTag> = emptySet(),
        isBasalMorning: Boolean = false
    ) {
        val current = uiState.value
        val skinCelsius = current.activeSkinTempCelsius ?: return
        val bodyCelsius = current.activeBodyTempCelsius ?: return
        val timestamp = current.activeTimestampMillis ?: System.currentTimeMillis()

        saveReadingInternal(
            skinCelsius = skinCelsius,
            bodyCelsius = bodyCelsius,
            location = current.location,
            tagId = current.activeTagId,
            timestampMillis = timestamp,
            source = TemperatureRecord.SOURCE_NTAG5,
            note = note.trim(),
            tags = tags,
            isBasalMorning = isBasalMorning,
            announce = "Saved ${current.unit.format(bodyCelsius)}"
        )
    }

    fun saveManualReading(
        temperatureInCurrentUnit: Float,
        location: BodyTempLocation,
        note: String,
        tags: Set<SymptomTag> = emptySet(),
        isBasalMorning: Boolean = false,
        timestampMillis: Long = System.currentTimeMillis()
    ) {
        val currentUnit = uiState.value.unit
        val bodyCelsius = currentUnit.toCelsius(temperatureInCurrentUnit)
        saveReadingInternal(
            skinCelsius = null,
            bodyCelsius = bodyCelsius,
            location = location,
            tagId = null,
            timestampMillis = timestampMillis,
            source = TemperatureRecord.SOURCE_MANUAL,
            note = note.trim(),
            tags = tags,
            isBasalMorning = isBasalMorning,
            announce = "Logged ${currentUnit.format(bodyCelsius)}"
        )
    }

    private fun saveReadingInternal(
        skinCelsius: Float?,
        bodyCelsius: Float,
        location: BodyTempLocation,
        tagId: String?,
        timestampMillis: Long,
        source: String,
        note: String,
        tags: Set<SymptomTag>,
        isBasalMorning: Boolean,
        announce: String
    ) {
        viewModelScope.launch {
            dao.insert(
                TemperatureRecord(
                    timestampMillis = timestampMillis,
                    bodyTempCelsius = bodyCelsius,
                    skinTempCelsius = skinCelsius,
                    location = location.name,
                    tagId = tagId,
                    source = source,
                    note = note,
                    tags = SymptomTag.toCsv(tags),
                    isBasalMorning = isBasalMorning
                )
            )
            _events.tryEmit(BioTempUiEvent.ShowMessage(announce))
        }
    }

    fun exportCsv() {
        val records = uiState.value.allRecordsDesc
        if (records.isEmpty()) {
            _events.tryEmit(BioTempUiEvent.ShowMessage("No readings to export yet"))
            return
        }
        val ok = ReportExporter.shareCsv(appContext, records)
        if (!ok) {
            _events.tryEmit(BioTempUiEvent.ShowMessage("Could not create CSV export"))
        }
    }

    fun exportDoctorPdf() {
        val current = uiState.value
        if (current.allRecordsDesc.isEmpty()) {
            _events.tryEmit(BioTempUiEvent.ShowMessage("No readings to export yet"))
            return
        }
        val ok = ReportExporter.shareDoctorPdf(
            context = appContext,
            recordsDesc = current.allRecordsDesc,
            snapshot = current.wellness,
            unit = current.unit
        )
        if (!ok) {
            _events.tryEmit(BioTempUiEvent.ShowMessage("Could not create PDF report"))
        }
    }

    fun deleteRecord(record: TemperatureRecord) {
        viewModelScope.launch {
            dao.deleteById(record.id)
            _events.tryEmit(BioTempUiEvent.ShowMessage("Reading deleted"))
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            dao.deleteAll()
            _events.tryEmit(BioTempUiEvent.ShowMessage("History cleared"))
        }
    }
}
