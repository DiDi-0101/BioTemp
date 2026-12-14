package com.example.bodytemp3.analytics

import com.example.bodytemp3.data.SymptomTag
import com.example.bodytemp3.data.TemperatureRecord
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.sqrt

enum class DaySlot(val label: String, val shortLabel: String, val defaultRangeText: String) {
    MORNING("Morning", "AM", "04:00 – 11:59"),
    AFTERNOON("Afternoon", "Mid", "12:00 – 17:59"),
    EVENING("Evening", "PM", "18:00 – 03:59");

    companion object {
        fun fromTimestamp(timestampMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): DaySlot {
            val cal = Calendar.getInstance(timeZone).apply { timeInMillis = timestampMillis }
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            return when (hour) {
                in 4..11 -> MORNING
                in 12..17 -> AFTERNOON
                else -> EVENING
            }
        }
    }
}

enum class BaselineStatus {
    COLLECTING,
    NORMAL,
    LOW_SHIFT,
    SLIGHTLY_ELEVATED,
    FEVER_ALERT
}

data class BaselineInsight(
    val status: BaselineStatus,
    val baselineCelsius: Float?,
    val stdDevCelsius: Float?,
    val latestCelsius: Float?,
    val deltaCelsius: Float?,
    val sampleCount: Int,
    val headline: String,
    val detail: String
)

data class TodaySlotCheckIn(
    val morningDone: Boolean,
    val afternoonDone: Boolean,
    val eveningDone: Boolean
) {
    val completedCount: Int
        get() = listOf(morningDone, afternoonDone, eveningDone).count { it }
}

data class CircadianInsight(
    val morningAvgCelsius: Float?,
    val afternoonAvgCelsius: Float?,
    val eveningAvgCelsius: Float?,
    val morningCount: Int,
    val afternoonCount: Int,
    val eveningCount: Int,
    val dailySwingCelsius: Float?,
    val todayCheckIn: TodaySlotCheckIn,
    val rhythmStatus: String,
    val detail: String
)

enum class FeverRecoveryStatus {
    CLEAR,
    ACTIVE_FEVER,
    RECOVERING
}

data class FeverRecoveryInsight(
    val status: FeverRecoveryStatus,
    val peakCelsius: Float?,
    val feverFreeHours: Int?,
    val episodeDurationHours: Int?,
    val recentTags: List<SymptomTag>,
    val headline: String,
    val detail: String
)

enum class StrainLevel {
    COLLECTING,
    STEADY,
    MILD_STRAIN,
    ELEVATED_STRAIN
}

data class StrainInsight(
    val level: StrainLevel,
    val recentMorningAvgCelsius: Float?,
    val baselineMorningCelsius: Float?,
    val deltaCelsius: Float?,
    val headline: String,
    val detail: String
)

enum class BasalPhaseStatus {
    COLLECTING,
    PRE_SHIFT,
    THERMAL_SHIFT_DETECTED
}

data class BasalPoint(
    val dayKey: String,
    val timestampMillis: Long,
    val tempCelsius: Float
)

data class BasalInsight(
    val status: BasalPhaseStatus,
    val coverlineCelsius: Float?,
    val latestBasalCelsius: Float?,
    val deltaFromCoverline: Float?,
    val recentPointsAsc: List<BasalPoint>,
    val headline: String,
    val detail: String
)

data class WellnessSnapshot(
    val baseline: BaselineInsight,
    val circadian: CircadianInsight,
    val feverRecovery: FeverRecoveryInsight,
    val strain: StrainInsight,
    val basal: BasalInsight
)

object WellnessAnalytics {

    private const val DAY_MS = 24L * 60L * 60L * 1000L
    private const val HOUR_MS = 60L * 60L * 1000L
    private const val CLASSIC_FEVER_C = 38.0f

    fun analyze(
        recordsDesc: List<TemperatureRecord>,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): WellnessSnapshot {
        val recordsAsc = recordsDesc.asReversed()
        val baseline = computeBaseline(recordsAsc, nowMillis, timeZone)
        val circadian = computeCircadian(recordsAsc, nowMillis, timeZone)
        val feverRecovery = computeFeverRecovery(recordsAsc, baseline.baselineCelsius, nowMillis)
        val strain = computeStrain(recordsAsc, timeZone)
        val basal = computeBasal(recordsAsc, timeZone)

        return WellnessSnapshot(
            baseline = baseline,
            circadian = circadian,
            feverRecovery = feverRecovery,
            strain = strain,
            basal = basal
        )
    }

    private fun computeBaseline(
        recordsAsc: List<TemperatureRecord>,
        nowMillis: Long,
        timeZone: TimeZone
    ): BaselineInsight {
        if (recordsAsc.isEmpty()) {
            return BaselineInsight(
                status = BaselineStatus.COLLECTING,
                baselineCelsius = null,
                stdDevCelsius = null,
                latestCelsius = null,
                deltaCelsius = null,
                sampleCount = 0,
                headline = "Building your personal baseline",
                detail = "Log at least 3 readings (morning, afternoon, evening) to learn your normal temperature."
            )
        }

        val cutoff30d = nowMillis - 30L * DAY_MS
        val recent30d = recordsAsc.filter { it.timestampMillis >= cutoff30d }.ifEmpty { recordsAsc }
        val nonFever = recent30d.filter { it.bodyTempCelsius < CLASSIC_FEVER_C }
        val baselinePool = if (nonFever.size >= 3) nonFever else recent30d

        val latest = recordsAsc.last()
        val latestTemp = latest.bodyTempCelsius

        if (baselinePool.size < 3) {
            val status = when {
                latestTemp >= CLASSIC_FEVER_C -> BaselineStatus.FEVER_ALERT
                latestTemp >= 37.5f -> BaselineStatus.SLIGHTLY_ELEVATED
                latestTemp < 35.5f -> BaselineStatus.LOW_SHIFT
                else -> BaselineStatus.COLLECTING
            }
            return BaselineInsight(
                status = status,
                baselineCelsius = baselinePool.map { it.bodyTempCelsius }.average().toFloat(),
                stdDevCelsius = null,
                latestCelsius = latestTemp,
                deltaCelsius = null,
                sampleCount = baselinePool.size,
                headline = if (status == BaselineStatus.FEVER_ALERT) {
                    "Elevated temperature detected"
                } else {
                    "Learning baseline (${baselinePool.size}/3 readings)"
                },
                detail = "Save ${3 - baselinePool.size} more reading(s) to unlock personalized shift alerts."
            )
        }

        val temps = baselinePool.map { it.bodyTempCelsius }
        val overallAvg = temps.average().toFloat()
        val variance = temps.map { (it - overallAvg) * (it - overallAvg) }.average().toFloat()
        val stdDev = sqrt(variance)

        // Prefer slot-matched baseline when at least 3 readings exist in that time of day
        val latestSlot = DaySlot.fromTimestamp(latest.timestampMillis, timeZone)
        val slotPool = baselinePool.filter { DaySlot.fromTimestamp(it.timestampMillis, timeZone) == latestSlot }
        val referenceBaseline = if (slotPool.size >= 3) {
            slotPool.map { it.bodyTempCelsius }.average().toFloat()
        } else {
            overallAvg
        }

        val delta = latestTemp - referenceBaseline
        val status = when {
            latestTemp >= CLASSIC_FEVER_C || delta >= 0.85f -> BaselineStatus.FEVER_ALERT
            delta >= 0.45f || latestTemp >= 37.6f -> BaselineStatus.SLIGHTLY_ELEVATED
            delta <= -0.55f || latestTemp < 35.5f -> BaselineStatus.LOW_SHIFT
            else -> BaselineStatus.NORMAL
        }

        val (headline, detail) = when (status) {
            BaselineStatus.FEVER_ALERT ->
                "High temperature shift" to "Significantly above your personal ${latestSlot.label.lowercase()} baseline. Rest, hydrate, and consult a healthcare professional if symptoms persist."
            BaselineStatus.SLIGHTLY_ELEVATED ->
                "Slightly above personal baseline" to "Higher than your typical ${latestSlot.label.lowercase()} reading. Re-check in a few hours to watch the trend."
            BaselineStatus.LOW_SHIFT ->
                "Below personal baseline" to "Lower than your usual ${latestSlot.label.lowercase()} reading. Ensure the patch sits firmly on warm skin."
            BaselineStatus.NORMAL ->
                "Within your personal normal zone" to "Consistent with your ${baselinePool.size}-reading personal baseline."
            BaselineStatus.COLLECTING ->
                "Building baseline" to "Keep logging readings."
        }

        return BaselineInsight(
            status = status,
            baselineCelsius = overallAvg,
            stdDevCelsius = stdDev,
            latestCelsius = latestTemp,
            deltaCelsius = delta,
            sampleCount = baselinePool.size,
            headline = headline,
            detail = detail
        )
    }

    private fun computeCircadian(
        recordsAsc: List<TemperatureRecord>,
        nowMillis: Long,
        timeZone: TimeZone
    ): CircadianInsight {
        val todayKey = dayKeyFor(nowMillis, timeZone)
        val todayRecords = recordsAsc.filter { dayKeyFor(it.timestampMillis, timeZone) == todayKey }
        val todaySlots = todayRecords.map { DaySlot.fromTimestamp(it.timestampMillis, timeZone) }.toSet()

        val todayCheckIn = TodaySlotCheckIn(
            morningDone = DaySlot.MORNING in todaySlots,
            afternoonDone = DaySlot.AFTERNOON in todaySlots,
            eveningDone = DaySlot.EVENING in todaySlots
        )

        val cutoff14d = nowMillis - 14L * DAY_MS
        val recent = recordsAsc.filter { it.timestampMillis >= cutoff14d }.ifEmpty { recordsAsc }
        val morning = recent.filter { DaySlot.fromTimestamp(it.timestampMillis, timeZone) == DaySlot.MORNING }
        val afternoon = recent.filter { DaySlot.fromTimestamp(it.timestampMillis, timeZone) == DaySlot.AFTERNOON }
        val evening = recent.filter { DaySlot.fromTimestamp(it.timestampMillis, timeZone) == DaySlot.EVENING }

        val morningAvg = morning.takeIf { it.isNotEmpty() }?.map { it.bodyTempCelsius }?.average()?.toFloat()
        val afternoonAvg = afternoon.takeIf { it.isNotEmpty() }?.map { it.bodyTempCelsius }?.average()?.toFloat()
        val eveningAvg = evening.takeIf { it.isNotEmpty() }?.map { it.bodyTempCelsius }?.average()?.toFloat()

        val laterPeak = listOfNotNull(afternoonAvg, eveningAvg).maxOrNull()
        val swing = if (morningAvg != null && laterPeak != null) laterPeak - morningAvg else null

        val (rhythmStatus, detail) = when {
            morningAvg == null || laterPeak == null ->
                "Log 3x/day to map rhythm" to "Record morning, afternoon, and evening temperatures to chart your natural daily temperature wave."
            swing != null && swing in 0.15f..0.90f ->
                "Healthy daily rhythm" to "Your temperature naturally rises from morning to later in the day—a normal circadian pattern."
            swing != null && swing > 0.90f ->
                "Wide daily swing" to "Larger-than-typical difference between morning and evening readings. Can reflect exercise, stress, or fever spikes."
            swing != null && abs(swing) < 0.15f ->
                "Flat daily curve" to "Very little difference between morning and later readings. Sleep schedule shifts or stress can flatten circadian rhythm."
            else ->
                "Inverted daily pattern" to "Morning readings are averaging warmer than afternoon/evening—common with shift work, jet lag, or overnight elevation."
        }

        return CircadianInsight(
            morningAvgCelsius = morningAvg,
            afternoonAvgCelsius = afternoonAvg,
            eveningAvgCelsius = eveningAvg,
            morningCount = morning.size,
            afternoonCount = afternoon.size,
            eveningCount = evening.size,
            dailySwingCelsius = swing,
            todayCheckIn = todayCheckIn,
            rhythmStatus = rhythmStatus,
            detail = detail
        )
    }

    private fun computeFeverRecovery(
        recordsAsc: List<TemperatureRecord>,
        baselineCelsius: Float?,
        nowMillis: Long
    ): FeverRecoveryInsight {
        val cutoff72h = nowMillis - 72L * HOUR_MS
        val recent72h = recordsAsc.filter { it.timestampMillis >= cutoff72h }
        val feverThreshold = if (baselineCelsius != null) {
            minOf(CLASSIC_FEVER_C, baselineCelsius + 0.85f).coerceAtLeast(37.7f)
        } else {
            CLASSIC_FEVER_C
        }

        val recentTags = recent72h
            .flatMap { it.symptomTags }
            .distinct()
            .take(5)

        val elevatedInWindow = recent72h.filter { it.bodyTempCelsius >= feverThreshold }
        if (elevatedInWindow.isEmpty()) {
            return FeverRecoveryInsight(
                status = FeverRecoveryStatus.CLEAR,
                peakCelsius = null,
                feverFreeHours = null,
                episodeDurationHours = null,
                recentTags = recentTags,
                headline = "Clear — No recent fever",
                detail = "All readings over the last 72 hours are below your elevated fever threshold."
            )
        }

        val peak = elevatedInWindow.maxOf { it.bodyTempCelsius }
        val firstElevated = elevatedInWindow.first()
        val lastElevated = elevatedInWindow.last()
        val latest = recent72h.last()

        return if (latest.bodyTempCelsius >= feverThreshold) {
            val durationHours = ((latest.timestampMillis - firstElevated.timestampMillis) / HOUR_MS)
                .toInt()
                .coerceAtLeast(1)
            FeverRecoveryInsight(
                status = FeverRecoveryStatus.ACTIVE_FEVER,
                peakCelsius = peak,
                feverFreeHours = 0,
                episodeDurationHours = durationHours,
                recentTags = recentTags,
                headline = "Elevated episode active",
                detail = "Tracking elevated readings over the last ${durationHours}h. Log symptoms or medication tags to follow recovery."
            )
        } else {
            val feverFreeHours = ((nowMillis - lastElevated.timestampMillis) / HOUR_MS)
                .toInt()
                .coerceAtLeast(1)
            val confirmed = feverFreeHours >= 24
            FeverRecoveryInsight(
                status = FeverRecoveryStatus.RECOVERING,
                peakCelsius = peak,
                feverFreeHours = feverFreeHours,
                episodeDurationHours = ((lastElevated.timestampMillis - firstElevated.timestampMillis) / HOUR_MS)
                    .toInt()
                    .coerceAtLeast(1),
                recentTags = recentTags,
                headline = if (confirmed) {
                    "Fever-free for ${feverFreeHours}h (24h+)"
                } else {
                    "Recovering • ${feverFreeHours}h fever-free"
                },
                detail = if (confirmed) {
                    "Back within normal range for over 24 hours since your recent peak."
                } else {
                    "Temperature has dropped back below threshold. Continue 3x/day checks to confirm 24h recovery."
                }
            )
        }
    }

    private fun computeStrain(
        recordsAsc: List<TemperatureRecord>,
        timeZone: TimeZone
    ): StrainInsight {
        val morningByDay = recordsAsc
            .filter { DaySlot.fromTimestamp(it.timestampMillis, timeZone) == DaySlot.MORNING }
            .groupBy { dayKeyFor(it.timestampMillis, timeZone) }
            .entries
            .sortedBy { it.key }
            .map { (_, list) -> list.minBy { it.timestampMillis }.bodyTempCelsius }

        if (morningByDay.size < 4) {
            return StrainInsight(
                level = StrainLevel.COLLECTING,
                recentMorningAvgCelsius = morningByDay.lastOrNull(),
                baselineMorningCelsius = null,
                deltaCelsius = null,
                headline = "Morning recovery baseline (${morningByDay.size}/4 days)",
                detail = "Log morning readings across 4+ days to track resting strain and recovery signals."
            )
        }

        val recentDays = morningByDay.takeLast(2)
        val priorDays = morningByDay.dropLast(2).takeLast(14)
        val recentAvg = recentDays.average().toFloat()
        val baselineAvg = priorDays.average().toFloat()
        val delta = recentAvg - baselineAvg

        val (level, headline, detail) = when {
            delta >= 0.45f -> Triple(
                StrainLevel.ELEVATED_STRAIN,
                "Elevated morning strain signal",
                "Your last 2 morning readings are notably above your usual morning average—consider extra rest and hydration."
            )
            delta >= 0.25f -> Triple(
                StrainLevel.MILD_STRAIN,
                "Mild morning elevation",
                "Slightly warmer mornings than usual. Could reflect heavy training, poor sleep, or early stress."
            )
            else -> Triple(
                StrainLevel.STEADY,
                "Steady resting recovery",
                "Recent morning readings match your resting baseline—a positive recovery indicator."
            )
        }

        return StrainInsight(
            level = level,
            recentMorningAvgCelsius = recentAvg,
            baselineMorningCelsius = baselineAvg,
            deltaCelsius = delta,
            headline = headline,
            detail = detail
        )
    }

    private fun computeBasal(
        recordsAsc: List<TemperatureRecord>,
        timeZone: TimeZone
    ): BasalInsight {
        // Use explicitly flagged basal readings first; if none, fall back to earliest morning reading per day
        val flagged = recordsAsc.filter { it.isBasalMorning }
        val source = flagged.ifEmpty {
            recordsAsc.filter { rec ->
                val cal = Calendar.getInstance(timeZone).apply { timeInMillis = rec.timestampMillis }
                val hour = cal.get(Calendar.HOUR_OF_DAY)
                hour in 4..10
            }
        }

        val dailyPoints = source
            .groupBy { dayKeyFor(it.timestampMillis, timeZone) }
            .entries
            .sortedBy { it.key }
            .map { (key, list) ->
                val earliest = list.minBy { it.timestampMillis }
                BasalPoint(
                    dayKey = key,
                    timestampMillis = earliest.timestampMillis,
                    tempCelsius = earliest.bodyTempCelsius
                )
            }
            .takeLast(21)

        if (dailyPoints.size < 6) {
            return BasalInsight(
                status = BasalPhaseStatus.COLLECTING,
                coverlineCelsius = null,
                latestBasalCelsius = dailyPoints.lastOrNull()?.tempCelsius,
                deltaFromCoverline = null,
                recentPointsAsc = dailyPoints,
                headline = "Collecting waking basal readings (${dailyPoints.size}/6 days)",
                detail = "Take your temperature right after waking each morning to calculate your basal coverline."
            )
        }

        val latest = dailyPoints.last()
        if (dailyPoints.size >= 9) {
            val lastThree = dailyPoints.takeLast(3)
            val prevSix = dailyPoints.dropLast(3).takeLast(6)
            val coverline = prevSix.maxOf { it.tempCelsius }
            val shiftDetected = lastThree.all { it.tempCelsius >= coverline + 0.18f }
            val delta = latest.tempCelsius - coverline

            if (shiftDetected) {
                return BasalInsight(
                    status = BasalPhaseStatus.THERMAL_SHIFT_DETECTED,
                    coverlineCelsius = coverline,
                    latestBasalCelsius = latest.tempCelsius,
                    deltaFromCoverline = delta,
                    recentPointsAsc = dailyPoints,
                    headline = "Sustained basal shift detected",
                    detail = "3 consecutive waking temperatures sit at least +0.2 °C above your 6-day coverline."
                )
            }
            return BasalInsight(
                status = BasalPhaseStatus.PRE_SHIFT,
                coverlineCelsius = coverline,
                latestBasalCelsius = latest.tempCelsius,
                deltaFromCoverline = delta,
                recentPointsAsc = dailyPoints,
                headline = "Pre-shift basal range",
                detail = "Waking temperatures remain near or below your 6-day coverline."
            )
        }

        val coverline = dailyPoints.dropLast(1).takeLast(6).maxOf { it.tempCelsius }
        return BasalInsight(
            status = BasalPhaseStatus.PRE_SHIFT,
            coverlineCelsius = coverline,
            latestBasalCelsius = latest.tempCelsius,
            deltaFromCoverline = latest.tempCelsius - coverline,
            recentPointsAsc = dailyPoints,
            headline = "Tracking basal trend (${dailyPoints.size} days)",
            detail = "Log 9+ mornings to automatically evaluate 3-over-6 thermal shifts."
        )
    }

    private fun dayKeyFor(timestampMillis: Long, timeZone: TimeZone): String {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = timestampMillis }
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        return "%04d-%02d-%02d".format(y, m, d)
    }
}
