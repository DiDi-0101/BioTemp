package com.example.bodytemp3.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.bodytemp3.nfc.BodyTempLocation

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
    val note: String = ""
) {
    val bodyTempLocation: BodyTempLocation
        get() = BodyTempLocation.fromNameOrDefault(location)

    val isNfcReading: Boolean
        get() = source == SOURCE_NTAG5

    companion object {
        const val SOURCE_NTAG5 = "NTAG5"
        const val SOURCE_MANUAL = "MANUAL"
    }
}
