package com.example.bodytemp3

import com.example.bodytemp3.analytics.BasalPhaseStatus
import com.example.bodytemp3.analytics.BaselineStatus
import com.example.bodytemp3.analytics.DaySlot
import com.example.bodytemp3.analytics.FeverRecoveryStatus
import com.example.bodytemp3.analytics.StrainLevel
import com.example.bodytemp3.analytics.WellnessAnalytics
import com.example.bodytemp3.data.SymptomTag
import com.example.bodytemp3.data.TemperatureRecord
import com.example.bodytemp3.export.ReportExporter
import com.example.bodytemp3.nfc.TemperatureUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class WellnessAnalyticsAndExportTest {

    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    private fun ts(dayOffset: Int, hour: Int): Long {
        val cal = Calendar.getInstance(utc).apply {
            set(2026, Calendar.DECEMBER, 1, hour, 0, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, dayOffset)
        }
        return cal.timeInMillis
    }

    @Test
    fun `personal baseline detects normal and fever shift accurately`() {
        val recordsAsc = listOf(
            TemperatureRecord(1, ts(0, 8), 36.40f),
            TemperatureRecord(2, ts(0, 14), 36.75f),
            TemperatureRecord(3, ts(0, 20), 36.85f),
            TemperatureRecord(4, ts(1, 8), 36.45f),
            TemperatureRecord(5, ts(1, 14), 38.20f) // Fever spike
        )
        val snapshot = WellnessAnalytics.analyze(recordsAsc.asReversed(), nowMillis = ts(1, 15), timeZone = utc)

        assertEquals(BaselineStatus.FEVER_ALERT, snapshot.baseline.status)
        assertNotNull(snapshot.baseline.baselineCelsius)
        assertTrue(snapshot.baseline.baselineCelsius!! < 37.0f)
        assertEquals(FeverRecoveryStatus.ACTIVE_FEVER, snapshot.feverRecovery.status)
        assertEquals(38.20f, snapshot.feverRecovery.peakCelsius!!, 0.01f)
    }

    @Test
    fun `circadian analysis computes morning afternoon evening averages and daily swing`() {
        val recordsAsc = listOf(
            TemperatureRecord(1, ts(0, 7), 36.30f),
            TemperatureRecord(2, ts(0, 14), 36.70f),
            TemperatureRecord(3, ts(0, 20), 36.90f),
            TemperatureRecord(4, ts(1, 8), 36.40f),
            TemperatureRecord(5, ts(1, 15), 36.80f),
            TemperatureRecord(6, ts(1, 21), 36.90f)
        )
        val snapshot = WellnessAnalytics.analyze(recordsAsc.asReversed(), nowMillis = ts(1, 22), timeZone = utc)

        assertEquals(DaySlot.MORNING, DaySlot.fromTimestamp(ts(0, 7), utc))
        assertEquals(DaySlot.AFTERNOON, DaySlot.fromTimestamp(ts(0, 14), utc))
        assertEquals(DaySlot.EVENING, DaySlot.fromTimestamp(ts(0, 20), utc))

        assertEquals(36.35f, snapshot.circadian.morningAvgCelsius!!, 0.01f)
        assertEquals(36.75f, snapshot.circadian.afternoonAvgCelsius!!, 0.01f)
        assertEquals(36.90f, snapshot.circadian.eveningAvgCelsius!!, 0.01f)
        assertEquals(0.55f, snapshot.circadian.dailySwingCelsius!!, 0.01f)
        assertEquals(3, snapshot.circadian.todayCheckIn.completedCount)
        assertEquals("Healthy daily rhythm", snapshot.circadian.rhythmStatus)
    }

    @Test
    fun `fever recovery confirms 24h plus fever-free status`() {
        val recordsAsc = listOf(
            TemperatureRecord(1, ts(0, 8), 36.60f),
            TemperatureRecord(2, ts(0, 14), 38.40f, tags = SymptomTag.toCsv(listOf(SymptomTag.CHILLS, SymptomTag.MEDICATION))),
            TemperatureRecord(3, ts(1, 8), 36.90f),
            TemperatureRecord(4, ts(1, 16), 36.75f)
        )
        val snapshot = WellnessAnalytics.analyze(recordsAsc.asReversed(), nowMillis = ts(1, 18), timeZone = utc)

        assertEquals(FeverRecoveryStatus.RECOVERING, snapshot.feverRecovery.status)
        assertTrue(snapshot.feverRecovery.feverFreeHours!! >= 24)
        assertTrue(snapshot.feverRecovery.recentTags.contains(SymptomTag.CHILLS))
        assertTrue(snapshot.feverRecovery.recentTags.contains(SymptomTag.MEDICATION))
    }

    @Test
    fun `morning strain flags elevated consecutive morning temperatures`() {
        val recordsAsc = listOf(
            TemperatureRecord(1, ts(0, 7), 36.35f),
            TemperatureRecord(2, ts(1, 7), 36.40f),
            TemperatureRecord(3, ts(2, 7), 36.38f),
            TemperatureRecord(4, ts(3, 7), 36.90f),
            TemperatureRecord(5, ts(4, 7), 36.95f)
        )
        val snapshot = WellnessAnalytics.analyze(recordsAsc.asReversed(), nowMillis = ts(4, 8), timeZone = utc)

        assertEquals(StrainLevel.ELEVATED_STRAIN, snapshot.strain.level)
        assertTrue(snapshot.strain.deltaCelsius!! >= 0.45f)
    }

    @Test
    fun `basal body temperature detects 3 over 6 thermal shift`() {
        val recordsAsc = listOf(
            TemperatureRecord(1, ts(0, 6), 36.30f, isBasalMorning = true),
            TemperatureRecord(2, ts(1, 6), 36.35f, isBasalMorning = true),
            TemperatureRecord(3, ts(2, 6), 36.32f, isBasalMorning = true),
            TemperatureRecord(4, ts(3, 6), 36.38f, isBasalMorning = true),
            TemperatureRecord(5, ts(4, 6), 36.34f, isBasalMorning = true),
            TemperatureRecord(6, ts(5, 6), 36.40f, isBasalMorning = true),
            // 3 consecutive mornings >= coverline (36.40) + 0.18
            TemperatureRecord(7, ts(6, 6), 36.68f, isBasalMorning = true),
            TemperatureRecord(8, ts(7, 6), 36.72f, isBasalMorning = true),
            TemperatureRecord(9, ts(8, 6), 36.75f, isBasalMorning = true)
        )
        val snapshot = WellnessAnalytics.analyze(recordsAsc.asReversed(), nowMillis = ts(8, 7), timeZone = utc)

        assertEquals(BasalPhaseStatus.THERMAL_SHIFT_DETECTED, snapshot.basal.status)
        assertEquals(36.40f, snapshot.basal.coverlineCelsius!!, 0.01f)
        assertEquals(0.35f, snapshot.basal.deltaFromCoverline!!, 0.01f)
    }

    @Test
    fun `temperature delta formatting scales Fahrenheit without adding 32`() {
        assertEquals("+0.50°C", TemperatureUnit.CELSIUS.formatDelta(0.5f, 2))
        assertEquals("+0.90°F", TemperatureUnit.FAHRENHEIT.formatDelta(0.5f, 2))
        assertEquals("-1.80°F", TemperatureUnit.FAHRENHEIT.formatDelta(-1.0f, 2))
    }

    @Test
    fun `CSV export includes headers, dual units, tags, and properly escapes commas`() {
        val records = listOf(
            TemperatureRecord(
                id = 1,
                timestampMillis = ts(0, 8),
                bodyTempCelsius = 37.0f,
                skinTempCelsius = 34.5f,
                tags = SymptomTag.toCsv(listOf(SymptomTag.HEADACHE, SymptomTag.MEDICATION)),
                note = "Rested, drank water",
                isBasalMorning = true
            )
        )
        val csv = ReportExporter.buildCsvContent(records)
        assertTrue(csv.startsWith("TimestampISO,Date,Time,DaySlot,BodyTemp_C,BodyTemp_F"))
        assertTrue(csv.contains("37.00,98.60,34.50"))
        assertTrue(csv.contains("Headache; Medication"))
        assertTrue(csv.contains("\"Rested, drank water\""))
    }
}
