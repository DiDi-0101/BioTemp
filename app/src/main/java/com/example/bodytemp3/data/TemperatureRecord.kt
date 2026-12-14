package com.example.bodytemp3.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.bodytemp3.nfc.BodyTempLocation

enum class SymptomTag(val label: String, val isMedication: Boolean = false, val isPositive: Boolean = false) {
    FEELING_GOOD("Feeling Good", isPositive = true),
    HEADACHE("Headache"),
    FATIGUE("Fatigue"),
    CHILLS("Chills"),
    SORE_THROAT("Sore Throat"),
    COUGH("Cough"),
    BODY_ACHES("Body Aches"),
    MEDICATION("Medication", isMedication = true),
    WORKOUT("Post-Workout");

    companion object {
        fun parseCsv(raw: String): List<SymptomTag> {
            if (raw.isBlank()) return emptyList()
            return raw.split(",")
                .map { it.trim() }
                .mapNotNull { key -> entries.firstOrNull { it.name.equals(key, ignoreCase = true) } }
                .distinct()
        }

        fun toCsv(tags: Collection<SymptomTag>): String =
            tags.distinct().joinToString(",") { it.name }
    }
}

@Entity(tableName = "temperature_records")
data class TemperatureRecord(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val timestampMillis: Long,
    val bodyTempCelsius: Float,
    val skinTempCelsius: Float? = null,
    val location: String = BodyTempLocation.ARM.name,
    val tagId: String? = null,
    val source: String = SOURCE_NTAG5,
    val note: String = "",
    val tags: String = "",
    val isBasalMorning: Boolean = false
) {
    val bodyTempLocation: BodyTempLocation
        get() = BodyTempLocation.fromNameOrDefault(location)

    val isNfcReading: Boolean
        get() = source == SOURCE_NTAG5

    val symptomTags: List<SymptomTag>
        get() = SymptomTag.parseCsv(tags)

    companion object {
        const val SOURCE_NTAG5 = "NTAG5"
        const val SOURCE_MANUAL = "MANUAL"
    }
}
