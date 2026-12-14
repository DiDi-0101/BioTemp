package com.example.bodytemp3.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.bodytemp3.analytics.BasalInsight
import com.example.bodytemp3.analytics.BasalPhaseStatus
import com.example.bodytemp3.analytics.BaselineInsight
import com.example.bodytemp3.analytics.BaselineStatus
import com.example.bodytemp3.analytics.CircadianInsight
import com.example.bodytemp3.analytics.FeverRecoveryInsight
import com.example.bodytemp3.analytics.FeverRecoveryStatus
import com.example.bodytemp3.analytics.StrainInsight
import com.example.bodytemp3.analytics.StrainLevel
import com.example.bodytemp3.data.ReminderSchedule
import com.example.bodytemp3.nfc.TemperatureUnit
import com.example.bodytemp3.reminders.ReminderScheduler
import com.example.bodytemp3.ui.BioTempUiState
import com.example.bodytemp3.ui.theme.BlueBorder
import com.example.bodytemp3.ui.theme.BlueBorderSubtle
import com.example.bodytemp3.ui.theme.BrightBlueAccent
import com.example.bodytemp3.ui.theme.CyanGlow
import com.example.bodytemp3.ui.theme.ElectricBlue
import com.example.bodytemp3.ui.theme.IceBlue
import com.example.bodytemp3.ui.theme.MidnightCard
import com.example.bodytemp3.ui.theme.MidnightCardElevated
import com.example.bodytemp3.ui.theme.PureBlack
import com.example.bodytemp3.ui.theme.PureWhite
import com.example.bodytemp3.ui.theme.SlateLight
import com.example.bodytemp3.ui.theme.SlateMuted
import com.example.bodytemp3.ui.theme.TempCoolBlue
import com.example.bodytemp3.ui.theme.TempElevatedAmber
import com.example.bodytemp3.ui.theme.TempFeverRed
import com.example.bodytemp3.ui.theme.TempNormalCyan

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InsightsScreen(
    uiState: BioTempUiState,
    onBasalTrackingChanged: (Boolean) -> Unit,
    onToggleReminders: (Boolean) -> Unit,
    onReminderTimeChanged: (Int, Int) -> Unit,
    onExportPdf: () -> Unit,
    onExportCsv: () -> Unit
) {
    var editingSlot by remember { mutableStateOf<Int?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            PersonalBaselineCard(
                insight = uiState.wellness.baseline,
                unit = uiState.unit
            )
        }

        item {
            CircadianRhythmCard(
                insight = uiState.wellness.circadian,
                unit = uiState.unit
            )
        }

        item {
            FeverRecoveryCard(
                insight = uiState.wellness.feverRecovery,
                unit = uiState.unit
            )
        }

        item {
            RecoveryStrainCard(
                insight = uiState.wellness.strain,
                unit = uiState.unit
            )
        }

        item {
            BasalTrackingCard(
                enabled = uiState.basalTrackingEnabled,
                insight = uiState.wellness.basal,
                unit = uiState.unit,
                onEnabledChanged = onBasalTrackingChanged
            )
        }

        item {
            DailyRemindersCard(
                schedule = uiState.reminderSchedule,
                onToggleReminders = onToggleReminders,
                onEditSlotTime = { slot -> editingSlot = slot }
            )
        }

        item {
            DoctorExportCard(
                recordCount = uiState.allRecordsDesc.size,
                onExportPdf = onExportPdf,
                onExportCsv = onExportCsv
            )
        }

        item {
            WellnessDisclaimerFooter()
        }
    }

    val slotToEdit = editingSlot
    if (slotToEdit != null) {
        val currentMinutes = when (slotToEdit) {
            0 -> uiState.reminderSchedule.morningMinutes
            1 -> uiState.reminderSchedule.afternoonMinutes
            else -> uiState.reminderSchedule.eveningMinutes
        }
        val slotTitle = when (slotToEdit) {
            0 -> "Morning Reminder"
            1 -> "Afternoon Reminder"
            else -> "Evening Reminder"
        }
        val pickerState = rememberTimePickerState(
            initialHour = (currentMinutes / 60).coerceIn(0, 23),
            initialMinute = (currentMinutes % 60).coerceIn(0, 59),
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { editingSlot = null },
            containerColor = MidnightCard,
            titleContentColor = PureWhite,
            title = { Text(slotTitle) },
            text = {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(
                        state = pickerState,
                        colors = TimePickerDefaults.colors(
                            clockDialColor = PureBlack,
                            clockDialSelectedContentColor = PureWhite,
                            clockDialUnselectedContentColor = SlateLight,
                            selectorColor = ElectricBlue,
                            containerColor = MidnightCard,
                            timeSelectorSelectedContainerColor = ElectricBlue,
                            timeSelectorUnselectedContainerColor = MidnightCardElevated,
                            timeSelectorSelectedContentColor = PureWhite,
                            timeSelectorUnselectedContentColor = SlateLight
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onReminderTimeChanged(slotToEdit, pickerState.hour * 60 + pickerState.minute)
                        editingSlot = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricBlue,
                        contentColor = PureWhite
                    )
                ) {
                    Text("Set Time", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingSlot = null }) {
                    Text("Cancel", color = SlateLight)
                }
            }
        )
    }
}

@Composable
private fun PersonalBaselineCard(
    insight: BaselineInsight,
    unit: TemperatureUnit
) {
    val accent = when (insight.status) {
        BaselineStatus.NORMAL -> TempNormalCyan
        BaselineStatus.SLIGHTLY_ELEVATED -> TempElevatedAmber
        BaselineStatus.FEVER_ALERT -> TempFeverRed
        BaselineStatus.LOW_SHIFT -> TempCoolBlue
        BaselineStatus.COLLECTING -> CyanGlow
    }

    InsightCardContainer(borderColor = accent.copy(alpha = 0.55f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Personal Baseline & Shift",
                style = MaterialTheme.typography.titleMedium,
                color = PureWhite
            )
            StatusBadge(
                text = when (insight.status) {
                    BaselineStatus.NORMAL -> "Normal"
                    BaselineStatus.SLIGHTLY_ELEVATED -> "Mild Shift"
                    BaselineStatus.FEVER_ALERT -> "High Shift"
                    BaselineStatus.LOW_SHIFT -> "Low Shift"
                    BaselineStatus.COLLECTING -> "Learning"
                },
                color = accent
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MiniMetricTile(
                label = "Your Baseline",
                value = insight.baselineCelsius?.let { unit.format(it, 2) } ?: "—",
                accent = CyanGlow,
                modifier = Modifier.weight(1f)
            )
            MiniMetricTile(
                label = "Latest vs Base",
                value = insight.deltaCelsius?.let { unit.formatDelta(it, 2) } ?: "—",
                accent = accent,
                modifier = Modifier.weight(1f)
            )
            MiniMetricTile(
                label = "Samples",
                value = "${insight.sampleCount}",
                accent = IceBlue,
                modifier = Modifier.weight(0.75f)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = insight.headline,
            style = MaterialTheme.typography.labelLarge,
            color = accent
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = insight.detail,
            style = MaterialTheme.typography.bodyMedium,
            color = SlateLight
        )
    }
}

@Composable
private fun CircadianRhythmCard(
    insight: CircadianInsight,
    unit: TemperatureUnit
) {
    InsightCardContainer {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Circadian Rhythm (3x / Day)",
                    style = MaterialTheme.typography.titleMedium,
                    color = PureWhite
                )
                Text(
                    text = insight.rhythmStatus,
                    style = MaterialTheme.typography.labelMedium,
                    color = CyanGlow
                )
            }
            StatusBadge(
                text = "Today ${insight.todayCheckIn.completedCount}/3",
                color = if (insight.todayCheckIn.completedCount == 3) TempNormalCyan else IceBlue
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Today's 3-slot check-in badges
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CircadianSlotTile(
                title = "Morning",
                avgText = insight.morningAvgCelsius?.let { unit.format(it, 1) } ?: "—",
                doneToday = insight.todayCheckIn.morningDone,
                count = insight.morningCount,
                modifier = Modifier.weight(1f)
            )
            CircadianSlotTile(
                title = "Afternoon",
                avgText = insight.afternoonAvgCelsius?.let { unit.format(it, 1) } ?: "—",
                doneToday = insight.todayCheckIn.afternoonDone,
                count = insight.afternoonCount,
                modifier = Modifier.weight(1f)
            )
            CircadianSlotTile(
                title = "Evening",
                avgText = insight.eveningAvgCelsius?.let { unit.format(it, 1) } ?: "—",
                doneToday = insight.todayCheckIn.eveningDone,
                count = insight.eveningCount,
                modifier = Modifier.weight(1f)
            )
        }

        // Visual circadian curve when at least 2 slots have data
        val slotValues = listOf(
            insight.morningAvgCelsius,
            insight.afternoonAvgCelsius,
            insight.eveningAvgCelsius
        )
        if (slotValues.count { it != null } >= 2) {
            Spacer(modifier = Modifier.height(12.dp))
            CircadianMiniWave(slotValues = slotValues)
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = insight.detail,
                style = MaterialTheme.typography.bodyMedium,
                color = SlateLight,
                modifier = Modifier.weight(1f)
            )
            insight.dailySwingCelsius?.let { swing ->
                Spacer(modifier = Modifier.width(10.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Daily Swing",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateMuted
                    )
                    Text(
                        text = unit.formatDelta(swing, 2),
                        style = MaterialTheme.typography.labelLarge,
                        color = CyanGlow
                    )
                }
            }
        }
    }
}

@Composable
private fun CircadianSlotTile(
    title: String,
    avgText: String,
    doneToday: Boolean,
    count: Int,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(PureBlack.copy(alpha = 0.55f))
            .border(
                1.dp,
                if (doneToday) CyanGlow.copy(alpha = 0.6f) else BlueBorderSubtle,
                RoundedCornerShape(14.dp)
            )
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = if (doneToday) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (doneToday) TempNormalCyan else SlateMuted,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = SlateLight
            )
        }
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = avgText,
            style = MaterialTheme.typography.titleMedium,
            color = PureWhite,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "$count logs",
            style = MaterialTheme.typography.labelSmall,
            color = SlateMuted
        )
    }
}

@Composable
private fun CircadianMiniWave(slotValues: List<Float?>) {
    val nonNull = slotValues.filterNotNull()
    val minV = nonNull.min() - 0.25f
    val maxV = nonNull.max() + 0.25f
    val span = (maxV - minV).coerceAtLeast(0.5f)

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(PureBlack.copy(alpha = 0.45f))
            .padding(horizontal = 24.dp, vertical = 10.dp)
    ) {
        val pts = mutableListOf<Offset>()
        slotValues.forEachIndexed { index, value ->
            if (value != null) {
                val x = size.width * (index / 2f)
                val norm = ((value - minV) / span).coerceIn(0f, 1f)
                val y = size.height * (1f - norm)
                pts.add(Offset(x, y))
            }
        }
        if (pts.size >= 2) {
            val path = Path().apply {
                moveTo(pts.first().x, pts.first().y)
                for (i in 0 until pts.lastIndex) {
                    val p0 = pts[i]
                    val p1 = pts[i + 1]
                    val midX = (p0.x + p1.x) / 2f
                    cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                }
            }
            drawPath(
                path = path,
                brush = Brush.horizontalGradient(listOf(BrightBlueAccent, CyanGlow)),
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )
        }
        pts.forEach { pt ->
            drawCircle(color = CyanGlow.copy(alpha = 0.28f), radius = 8.dp.toPx(), center = pt)
            drawCircle(color = BrightBlueAccent, radius = 4.dp.toPx(), center = pt)
            drawCircle(color = IceBlue, radius = 1.8.dp.toPx(), center = pt)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FeverRecoveryCard(
    insight: FeverRecoveryInsight,
    unit: TemperatureUnit
) {
    val accent = when (insight.status) {
        FeverRecoveryStatus.CLEAR -> TempNormalCyan
        FeverRecoveryStatus.ACTIVE_FEVER -> TempFeverRed
        FeverRecoveryStatus.RECOVERING -> TempElevatedAmber
    }

    InsightCardContainer(borderColor = if (insight.status == FeverRecoveryStatus.CLEAR) BlueBorder else accent.copy(alpha = 0.6f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Fever & Recovery Tracker",
                style = MaterialTheme.typography.titleMedium,
                color = PureWhite
            )
            StatusBadge(
                text = when (insight.status) {
                    FeverRecoveryStatus.CLEAR -> "Clear"
                    FeverRecoveryStatus.ACTIVE_FEVER -> "Active"
                    FeverRecoveryStatus.RECOVERING -> "Recovering"
                },
                color = accent
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = insight.headline,
            style = MaterialTheme.typography.labelLarge,
            color = accent
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = insight.detail,
            style = MaterialTheme.typography.bodyMedium,
            color = SlateLight
        )

        if (insight.peakCelsius != null || insight.feverFreeHours != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                insight.peakCelsius?.let { peak ->
                    MiniMetricTile(
                        label = "Recent Peak",
                        value = unit.format(peak, 2),
                        accent = TempFeverRed,
                        modifier = Modifier.weight(1f)
                    )
                }
                insight.feverFreeHours?.let { hrs ->
                    MiniMetricTile(
                        label = "Fever-Free",
                        value = "${hrs}h",
                        accent = if (hrs >= 24) TempNormalCyan else TempElevatedAmber,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (insight.recentTags.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Recent Tags (72h)",
                style = MaterialTheme.typography.labelSmall,
                color = SlateMuted
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                insight.recentTags.forEach { tag ->
                    val tagColor = when {
                        tag.isPositive -> TempNormalCyan
                        tag.isMedication -> IceBlue
                        else -> TempElevatedAmber
                    }
                    StatusBadge(text = tag.label, color = tagColor)
                }
            }
        }
    }
}

@Composable
private fun RecoveryStrainCard(
    insight: StrainInsight,
    unit: TemperatureUnit
) {
    val accent = when (insight.level) {
        StrainLevel.STEADY -> TempNormalCyan
        StrainLevel.MILD_STRAIN -> TempElevatedAmber
        StrainLevel.ELEVATED_STRAIN -> TempFeverRed
        StrainLevel.COLLECTING -> CyanGlow
    }

    InsightCardContainer {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Morning Recovery & Strain",
                style = MaterialTheme.typography.titleMedium,
                color = PureWhite
            )
            StatusBadge(
                text = when (insight.level) {
                    StrainLevel.STEADY -> "Steady"
                    StrainLevel.MILD_STRAIN -> "Mild Strain"
                    StrainLevel.ELEVATED_STRAIN -> "Elevated"
                    StrainLevel.COLLECTING -> "Collecting"
                },
                color = accent
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = insight.headline,
            style = MaterialTheme.typography.labelLarge,
            color = accent
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = insight.detail,
            style = MaterialTheme.typography.bodyMedium,
            color = SlateLight
        )

        if (insight.recentMorningAvgCelsius != null && insight.baselineMorningCelsius != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MiniMetricTile(
                    label = "Recent Mornings",
                    value = unit.format(insight.recentMorningAvgCelsius, 2),
                    accent = accent,
                    modifier = Modifier.weight(1f)
                )
                MiniMetricTile(
                    label = "Morning Baseline",
                    value = unit.format(insight.baselineMorningCelsius, 2),
                    accent = CyanGlow,
                    modifier = Modifier.weight(1f)
                )
                insight.deltaCelsius?.let { delta ->
                    MiniMetricTile(
                        label = "Shift",
                        value = unit.formatDelta(delta, 2),
                        accent = accent,
                        modifier = Modifier.weight(0.8f)
                    )
                }
            }
        }
    }
}

@Composable
private fun BasalTrackingCard(
    enabled: Boolean,
    insight: BasalInsight,
    unit: TemperatureUnit,
    onEnabledChanged: (Boolean) -> Unit
) {
    val accent = when (insight.status) {
        BasalPhaseStatus.THERMAL_SHIFT_DETECTED -> CyanGlow
        BasalPhaseStatus.PRE_SHIFT -> IceBlue
        BasalPhaseStatus.COLLECTING -> SlateLight
    }

    InsightCardContainer {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Basal / Cycle Tracking (BBT)",
                    style = MaterialTheme.typography.titleMedium,
                    color = PureWhite
                )
                Text(
                    text = "Optional first-thing-in-the-morning coverline & shift trend",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateLight
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Switch(
                checked = enabled,
                onCheckedChange = onEnabledChanged,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = PureWhite,
                    checkedTrackColor = ElectricBlue,
                    uncheckedThumbColor = SlateLight,
                    uncheckedTrackColor = PureBlack,
                    uncheckedBorderColor = BlueBorder
                )
            )
        }

        if (enabled) {
            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = BlueBorderSubtle)
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MiniMetricTile(
                    label = "Waking Basal",
                    value = insight.latestBasalCelsius?.let { unit.format(it, 2) } ?: "—",
                    accent = CyanGlow,
                    modifier = Modifier.weight(1f)
                )
                MiniMetricTile(
                    label = "6-Day Coverline",
                    value = insight.coverlineCelsius?.let { unit.format(it, 2) } ?: "—",
                    accent = IceBlue,
                    modifier = Modifier.weight(1f)
                )
                MiniMetricTile(
                    label = "vs Coverline",
                    value = insight.deltaFromCoverline?.let { unit.formatDelta(it, 2) } ?: "—",
                    accent = accent,
                    modifier = Modifier.weight(0.9f)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = insight.headline,
                style = MaterialTheme.typography.labelLarge,
                color = accent
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = insight.detail,
                style = MaterialTheme.typography.bodyMedium,
                color = SlateLight
            )
        }
    }
}

@Composable
private fun DailyRemindersCard(
    schedule: ReminderSchedule,
    onToggleReminders: (Boolean) -> Unit,
    onEditSlotTime: (Int) -> Unit
) {
    InsightCardContainer {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Outlined.NotificationsActive,
                    contentDescription = null,
                    tint = CyanGlow,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "3x Daily Scan Reminders",
                        style = MaterialTheme.typography.titleMedium,
                        color = PureWhite
                    )
                    Text(
                        text = "Morning, afternoon & evening nudges",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateLight
                    )
                }
            }
            Switch(
                checked = schedule.enabled,
                onCheckedChange = onToggleReminders,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = PureWhite,
                    checkedTrackColor = ElectricBlue,
                    uncheckedThumbColor = SlateLight,
                    uncheckedTrackColor = PureBlack,
                    uncheckedBorderColor = BlueBorder
                )
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ReminderTimeChip(
                label = "Morning",
                timeText = ReminderScheduler.formatMinutes(schedule.morningMinutes),
                enabled = schedule.enabled,
                onClick = { onEditSlotTime(0) },
                modifier = Modifier.weight(1f)
            )
            ReminderTimeChip(
                label = "Afternoon",
                timeText = ReminderScheduler.formatMinutes(schedule.afternoonMinutes),
                enabled = schedule.enabled,
                onClick = { onEditSlotTime(1) },
                modifier = Modifier.weight(1f)
            )
            ReminderTimeChip(
                label = "Evening",
                timeText = ReminderScheduler.formatMinutes(schedule.eveningMinutes),
                enabled = schedule.enabled,
                onClick = { onEditSlotTime(2) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ReminderTimeChip(
    label: String,
    timeText: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (enabled) MidnightCardElevated else PureBlack.copy(alpha = 0.45f))
            .border(
                1.dp,
                if (enabled) CyanGlow.copy(alpha = 0.5f) else BlueBorderSubtle,
                RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = SlateLight
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = timeText,
            style = MaterialTheme.typography.titleMedium,
            color = if (enabled) CyanGlow else SlateMuted,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun DoctorExportCard(
    recordCount: Int,
    onExportPdf: () -> Unit,
    onExportCsv: () -> Unit
) {
    InsightCardContainer {
        Text(
            text = "Doctor-Ready Export",
            style = MaterialTheme.typography.titleMedium,
            color = PureWhite
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = "Share a printable PDF summary (with trend chart & baseline) or raw CSV log.",
            style = MaterialTheme.typography.bodyMedium,
            color = SlateLight
        )
        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onExportPdf,
                enabled = recordCount > 0,
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricBlue,
                    contentColor = PureWhite,
                    disabledContainerColor = MidnightCardElevated,
                    disabledContentColor = SlateMuted
                )
            ) {
                Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("PDF Report", fontWeight = FontWeight.SemiBold)
            }

            OutlinedButton(
                onClick = onExportCsv,
                enabled = recordCount > 0,
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp),
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (recordCount > 0) CyanGlow.copy(alpha = 0.65f) else BlueBorderSubtle
                ),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = IceBlue,
                    disabledContentColor = SlateMuted
                )
            ) {
                Icon(Icons.Outlined.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Export CSV", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun WellnessDisclaimerFooter() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(PureBlack)
            .border(1.dp, BlueBorderSubtle, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = null,
            tint = SlateMuted,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "BioTemp provides personal trend insights for wellness tracking and doctor review — not medical diagnoses. Always consult a healthcare professional for persistent fever or symptoms.",
            style = MaterialTheme.typography.labelMedium,
            color = SlateMuted
        )
    }
}

@Composable
private fun InsightCardContainer(
    borderColor: Color = BlueBorder,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MidnightCard)
            .border(1.dp, borderColor, RoundedCornerShape(20.dp))
            .padding(16.dp)
    ) {
        content()
    }
}

@Composable
private fun MiniMetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(PureBlack.copy(alpha = 0.55f))
            .border(1.dp, BlueBorderSubtle, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 9.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = SlateMuted,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = accent,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun StatusBadge(text: String, color: Color) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = color
        )
    }
}
