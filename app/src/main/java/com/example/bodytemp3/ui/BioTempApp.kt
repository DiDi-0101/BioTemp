package com.example.bodytemp3.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DeviceThermostat
import androidx.compose.material.icons.outlined.Nfc
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.bodytemp3.analytics.BaselineStatus
import com.example.bodytemp3.analytics.DaySlot
import com.example.bodytemp3.analytics.WellnessAnalytics
import com.example.bodytemp3.data.SymptomTag
import com.example.bodytemp3.data.TemperatureRecord
import com.example.bodytemp3.nfc.BodyTempLocation
import com.example.bodytemp3.nfc.Ntag5SensorState
import com.example.bodytemp3.nfc.TemperatureUnit
import com.example.bodytemp3.ui.components.TemperatureHistoryChart
import com.example.bodytemp3.ui.screens.InsightsScreen
import com.example.bodytemp3.ui.theme.BioTempTheme
import com.example.bodytemp3.ui.theme.BlueBorder
import com.example.bodytemp3.ui.theme.BlueBorderSubtle
import com.example.bodytemp3.ui.theme.CyanGlow
import com.example.bodytemp3.ui.theme.DeepRoyalBlue
import com.example.bodytemp3.ui.theme.ElectricBlue
import com.example.bodytemp3.ui.theme.IceBlue
import com.example.bodytemp3.ui.theme.MidnightCard
import com.example.bodytemp3.ui.theme.MidnightCardElevated
import com.example.bodytemp3.ui.theme.ObsidianSurface
import com.example.bodytemp3.ui.theme.PureBlack
import com.example.bodytemp3.ui.theme.PureWhite
import com.example.bodytemp3.ui.theme.SlateLight
import com.example.bodytemp3.ui.theme.SlateMuted
import com.example.bodytemp3.ui.theme.StatusErrorRed
import com.example.bodytemp3.ui.theme.TempCoolBlue
import com.example.bodytemp3.ui.theme.TempElevatedAmber
import com.example.bodytemp3.ui.theme.TempFeverRed
import com.example.bodytemp3.ui.theme.TempNormalCyan
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class BioTempTab(val label: String, val icon: ImageVector) {
    MEASURE("Measure", Icons.Outlined.Nfc),
    INSIGHTS("Insights", Icons.Outlined.AutoAwesome),
    HISTORY("History", Icons.AutoMirrored.Outlined.ShowChart)
}

@Composable
fun BioTempApp(
    viewModel: BioTempViewModel,
    onOpenNfcSettings: () -> Unit,
    onToggleReminders: (Boolean) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is BioTempUiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    BioTempScreenContent(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onUnitSelected = viewModel::setUnit,
        onLocationSelected = viewModel::setLocation,
        onAutoSaveChanged = viewModel::setAutoSaveOnScan,
        onBasalTrackingChanged = viewModel::setBasalTrackingEnabled,
        onToggleReminders = onToggleReminders,
        onReminderTimeChanged = viewModel::setReminderTime,
        onSaveLiveReading = { tags, isBasal ->
            viewModel.saveCurrentSensorReading(tags = tags, isBasalMorning = isBasal)
        },
        onSaveManualReading = { valueInUnit, location, note, tags, isBasal ->
            viewModel.saveManualReading(valueInUnit, location, note, tags, isBasal)
        },
        onRangeSelected = viewModel::setHistoryRange,
        onDeleteRecord = viewModel::deleteRecord,
        onClearAllHistory = viewModel::clearAllHistory,
        onExportPdf = viewModel::exportDoctorPdf,
        onExportCsv = viewModel::exportCsv,
        onOpenNfcSettings = onOpenNfcSettings
    )
}

@Composable
private fun BioTempScreenContent(
    uiState: BioTempUiState,
    snackbarHostState: SnackbarHostState,
    onUnitSelected: (TemperatureUnit) -> Unit,
    onLocationSelected: (BodyTempLocation) -> Unit,
    onAutoSaveChanged: (Boolean) -> Unit,
    onBasalTrackingChanged: (Boolean) -> Unit,
    onToggleReminders: (Boolean) -> Unit,
    onReminderTimeChanged: (Int, Int) -> Unit,
    onSaveLiveReading: (Set<SymptomTag>, Boolean) -> Unit,
    onSaveManualReading: (Float, BodyTempLocation, String, Set<SymptomTag>, Boolean) -> Unit,
    onRangeSelected: (HistoryRange) -> Unit,
    onDeleteRecord: (TemperatureRecord) -> Unit,
    onClearAllHistory: () -> Unit,
    onExportPdf: () -> Unit,
    onExportCsv: () -> Unit,
    onOpenNfcSettings: () -> Unit,
    initialTab: BioTempTab = BioTempTab.MEASURE
) {
    var activeTab by remember { mutableStateOf(initialTab) }
    var showManualDialog by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack),
        containerColor = PureBlack,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = MidnightCardElevated,
                    contentColor = IceBlue,
                    actionColor = CyanGlow,
                    shape = RoundedCornerShape(14.dp)
                )
            }
        },
        topBar = {
            BioTempTopBar(
                unit = uiState.unit,
                onUnitSelected = onUnitSelected
            )
        },
        bottomBar = {
            BioTempBottomBar(
                activeTab = activeTab,
                historyCount = uiState.allRecordsDesc.size,
                onTabSelected = { activeTab = it }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (activeTab) {
                BioTempTab.MEASURE -> MeasureScreen(
                    uiState = uiState,
                    onLocationSelected = onLocationSelected,
                    onAutoSaveChanged = onAutoSaveChanged,
                    onSaveLiveReading = onSaveLiveReading,
                    onOpenManualDialog = { showManualDialog = true },
                    onOpenInsights = { activeTab = BioTempTab.INSIGHTS },
                    onOpenHistory = { activeTab = BioTempTab.HISTORY },
                    onOpenNfcSettings = onOpenNfcSettings
                )

                BioTempTab.INSIGHTS -> InsightsScreen(
                    uiState = uiState,
                    onBasalTrackingChanged = onBasalTrackingChanged,
                    onToggleReminders = onToggleReminders,
                    onReminderTimeChanged = onReminderTimeChanged,
                    onExportPdf = onExportPdf,
                    onExportCsv = onExportCsv
                )

                BioTempTab.HISTORY -> HistoryScreen(
                    uiState = uiState,
                    onRangeSelected = onRangeSelected,
                    onOpenManualDialog = { showManualDialog = true },
                    onDeleteRecord = onDeleteRecord,
                    onRequestClearAll = { showClearDialog = true },
                    onExportPdf = onExportPdf,
                    onExportCsv = onExportCsv
                )
            }
        }
    }

    if (showManualDialog) {
        ManualTemperatureDialog(
            unit = uiState.unit,
            defaultLocation = uiState.location,
            basalTrackingEnabled = uiState.basalTrackingEnabled,
            onDismiss = { showManualDialog = false },
            onSave = { tempInUnit, location, note, tags, isBasal ->
                onSaveManualReading(tempInUnit, location, note, tags, isBasal)
                showManualDialog = false
            }
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = MidnightCard,
            titleContentColor = PureWhite,
            textContentColor = SlateLight,
            title = { Text("Clear all history?") },
            text = { Text("This will permanently delete all saved temperature readings.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearAllHistory()
                        showClearDialog = false
                    }
                ) {
                    Text("Delete All", color = StatusErrorRed, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Cancel", color = CyanGlow)
                }
            }
        )
    }
}

@Composable
private fun BioTempTopBar(
    unit: TemperatureUnit,
    onUnitSelected: (TemperatureUnit) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(PureBlack)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            Brush.linearGradient(listOf(ElectricBlue, DeepRoyalBlue))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeviceThermostat,
                        contentDescription = null,
                        tint = PureWhite,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "BioTemp",
                        style = MaterialTheme.typography.titleLarge,
                        color = PureWhite
                    )
                    Text(
                        text = "NTAG 5 NFC Thermometer",
                        style = MaterialTheme.typography.labelMedium,
                        color = CyanGlow
                    )
                }
            }

            UnitTogglePill(
                selectedUnit = unit,
                onUnitSelected = onUnitSelected
            )
        }
        HorizontalDivider(color = BlueBorderSubtle, thickness = 1.dp)
    }
}

@Composable
private fun UnitTogglePill(
    selectedUnit: TemperatureUnit,
    onUnitSelected: (TemperatureUnit) -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(MidnightCard)
            .border(1.dp, BlueBorder, RoundedCornerShape(50))
            .padding(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TemperatureUnit.entries.forEach { option ->
            val isSelected = option == selectedUnit
            val label = if (option == TemperatureUnit.CELSIUS) "Celsius" else "Fahrenheit"
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 36.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (isSelected) ElectricBlue else Color.Transparent)
                    .semantics(mergeDescendants = true) {
                        contentDescription = label
                        selected = isSelected
                    }
                    .clickable(role = Role.RadioButton) { onUnitSelected(option) }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = option.symbol,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSelected) PureWhite else SlateLight
                )
            }
        }
    }
}

@Composable
private fun BioTempBottomBar(
    activeTab: BioTempTab,
    historyCount: Int,
    onTabSelected: (BioTempTab) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianSurface)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(color = BlueBorderSubtle, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BioTempTab.entries.forEach { tab ->
                val isSelected = tab == activeTab
                val tint = if (isSelected) CyanGlow else SlateMuted
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (isSelected) ElectricBlue.copy(alpha = 0.22f) else Color.Transparent)
                        .border(
                            width = 1.dp,
                            color = if (isSelected) CyanGlow.copy(alpha = 0.55f) else Color.Transparent,
                            shape = RoundedCornerShape(50)
                        )
                        .clickable { onTabSelected(tab) }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = tint,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (tab == BioTempTab.HISTORY && historyCount > 0) {
                            "${tab.label} ($historyCount)"
                        } else {
                            tab.label
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) PureWhite else SlateLight,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun MeasureScreen(
    uiState: BioTempUiState,
    onLocationSelected: (BodyTempLocation) -> Unit,
    onAutoSaveChanged: (Boolean) -> Unit,
    onSaveLiveReading: (Set<SymptomTag>, Boolean) -> Unit,
    onOpenManualDialog: () -> Unit,
    onOpenInsights: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenNfcSettings: () -> Unit
) {
    var pendingTags by remember { mutableStateOf(emptySet<SymptomTag>()) }
    var markAsBasal by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        TodayCheckInAndBaselineStrip(
            uiState = uiState,
            onOpenInsights = onOpenInsights
        )

        LiveSensorHeroCard(
            uiState = uiState,
            pendingTags = pendingTags,
            markAsBasal = markAsBasal,
            onToggleTag = { tag ->
                pendingTags = if (tag in pendingTags) pendingTags - tag else pendingTags + tag
            },
            onBasalChanged = { markAsBasal = it },
            onSaveLiveReading = {
                onSaveLiveReading(pendingTags, markAsBasal)
                pendingTags = emptySet()
                markAsBasal = false
            },
            onOpenManualDialog = onOpenManualDialog,
            onOpenNfcSettings = onOpenNfcSettings
        )

        PatchLocationCard(
            selectedLocation = uiState.location,
            autoSaveOnScan = uiState.autoSaveOnScan,
            onLocationSelected = onLocationSelected,
            onAutoSaveChanged = onAutoSaveChanged
        )

        if (uiState.allRecordsDesc.isNotEmpty()) {
            RecentTrendPreviewCard(
                recordsAsc = uiState.allRecordsDesc.take(12).asReversed(),
                unit = uiState.unit,
                onOpenHistory = onOpenHistory
            )
        }
    }
}

@Composable
private fun TodayCheckInAndBaselineStrip(
    uiState: BioTempUiState,
    onOpenInsights: () -> Unit
) {
    val baseline = uiState.wellness.baseline
    val checkIn = uiState.wellness.circadian.todayCheckIn
    val accent = when (baseline.status) {
        BaselineStatus.NORMAL -> TempNormalCyan
        BaselineStatus.SLIGHTLY_ELEVATED -> TempElevatedAmber
        BaselineStatus.FEVER_ALERT -> TempFeverRed
        BaselineStatus.LOW_SHIFT -> TempCoolBlue
        BaselineStatus.COLLECTING -> CyanGlow
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MidnightCard)
            .border(1.dp, BlueBorder, RoundedCornerShape(16.dp))
            .clickable(onClick = onOpenInsights)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = baseline.headline,
                style = MaterialTheme.typography.labelLarge,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val baseText = baseline.baselineCelsius?.let {
                "Baseline ${uiState.unit.format(it, 2)}"
            } ?: "Tap for Insights & 3x Reminders"
            Text(
                text = baseText,
                style = MaterialTheme.typography.labelMedium,
                color = SlateLight
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MiniSlotDot("AM", checkIn.morningDone)
            MiniSlotDot("Mid", checkIn.afternoonDone)
            MiniSlotDot("PM", checkIn.eveningDone)
        }
    }
}

@Composable
private fun MiniSlotDot(label: String, done: Boolean) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (done) ElectricBlue.copy(alpha = 0.25f) else PureBlack.copy(alpha = 0.5f))
            .border(1.dp, if (done) CyanGlow.copy(alpha = 0.6f) else BlueBorderSubtle, RoundedCornerShape(8.dp))
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (done) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (done) TempNormalCyan else SlateMuted,
            modifier = Modifier.size(12.dp)
        )
        Spacer(modifier = Modifier.width(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (done) PureWhite else SlateMuted
        )
    }
}

@Composable
private fun LiveSensorHeroCard(
    uiState: BioTempUiState,
    pendingTags: Set<SymptomTag>,
    markAsBasal: Boolean,
    onToggleTag: (SymptomTag) -> Unit,
    onBasalChanged: (Boolean) -> Unit,
    onSaveLiveReading: () -> Unit,
    onOpenManualDialog: () -> Unit,
    onOpenNfcSettings: () -> Unit
) {
    val sensorState = uiState.sensorState
    val isLiveReading = sensorState is Ntag5SensorState.Reading
    val isScanning = sensorState is Ntag5SensorState.WaitingForTag || isLiveReading

    val infiniteTransition = rememberInfiniteTransition(label = "nfcPulse")
    val pulseProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulseProgress"
    )

    val statusText: String
    val statusColor: Color
    when (sensorState) {
        Ntag5SensorState.NfcUnavailable -> {
            statusText = "NFC not available on this device"
            statusColor = TempElevatedAmber
        }

        Ntag5SensorState.NfcDisabled -> {
            statusText = "NFC is turned off"
            statusColor = TempElevatedAmber
        }

        Ntag5SensorState.WaitingForTag -> {
            statusText = "Hold NTAG 5 patch near phone"
            statusColor = CyanGlow
        }

        is Ntag5SensorState.Reading -> {
            statusText = "Live NTAG 5 reading"
            statusColor = TempNormalCyan
        }

        is Ntag5SensorState.TagRemoved -> {
            statusText = "Patch removed • showing last read"
            statusColor = IceBlue
        }

        is Ntag5SensorState.NotASensor -> {
            statusText = "Tag detected — not an NTAG 5 thermometer"
            statusColor = TempFeverRed
        }

        is Ntag5SensorState.NoPower -> {
            statusText = "Energy harvesting disabled on tag"
            statusColor = TempElevatedAmber
        }

        is Ntag5SensorState.NoValue -> {
            statusText = "Sensor warming up — hold steady"
            statusColor = CyanGlow
        }
    }

    val bodyTempC = uiState.activeBodyTempCelsius
    val skinTempC = uiState.activeSkinTempCelsius
    val altUnit = if (uiState.unit == TemperatureUnit.CELSIUS) {
        TemperatureUnit.FAHRENHEIT
    } else {
        TemperatureUnit.CELSIUS
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0D1D3B), MidnightCard)
                )
            )
            .border(
                width = 1.2.dp,
                color = if (isLiveReading) CyanGlow else BlueBorder,
                shape = RoundedCornerShape(24.dp)
            )
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Status pill
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(statusColor.copy(alpha = 0.14f))
                .border(1.dp, statusColor.copy(alpha = 0.45f), RoundedCornerShape(50))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(statusColor)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelLarge,
                color = statusColor
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Pulsing NFC Radar + Temperature Readout
        Box(
            modifier = Modifier.size(182.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val maxRadius = size.minDimension / 2f
                drawCircle(
                    color = ElectricBlue.copy(alpha = 0.22f),
                    radius = maxRadius * 0.88f,
                    style = Stroke(width = 1.5.dp.toPx())
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            ElectricBlue.copy(alpha = if (isLiveReading) 0.28f else 0.14f),
                            Color.Transparent
                        )
                    ),
                    radius = maxRadius * 0.92f
                )

                if (isScanning) {
                    val ringRadius = maxRadius * (0.42f + 0.56f * pulseProgress)
                    val ringAlpha = (1f - pulseProgress) * if (isLiveReading) 0.75f else 0.45f
                    drawCircle(
                        color = CyanGlow.copy(alpha = ringAlpha),
                        radius = ringRadius,
                        style = Stroke(width = 2.4.dp.toPx())
                    )
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (bodyTempC != null) {
                    Text(
                        text = uiState.unit.formatValueOnly(bodyTempC, decimals = 2),
                        style = MaterialTheme.typography.displayLarge,
                        color = PureWhite
                    )
                    Text(
                        text = uiState.unit.symbol,
                        style = MaterialTheme.typography.titleLarge,
                        color = CyanGlow
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = altUnit.format(bodyTempC, decimals = 2),
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateLight
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Nfc,
                        contentDescription = "NFC Scanner",
                        tint = CyanGlow,
                        modifier = Modifier.size(54.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "--.-- ${uiState.unit.symbol}",
                        style = MaterialTheme.typography.headlineSmall,
                        color = SlateLight
                    )
                }
            }
        }

        // Telemetry Strip: Skin Temp & Tag UID
        if (skinTempC != null || uiState.activeTagId != null) {
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(PureBlack.copy(alpha = 0.5f))
                    .border(1.dp, BlueBorderSubtle, RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "SKIN SENSOR (TMP117)",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateMuted
                    )
                    Text(
                        text = skinTempC?.let { uiState.unit.format(it, decimals = 2) } ?: "—",
                        style = MaterialTheme.typography.titleMedium,
                        color = IceBlue
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "PATCH UID",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateMuted
                    )
                    Text(
                        text = uiState.activeTagId ?: "—",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanGlow,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Quick Symptom / Medication tags for the reading being saved
        if (bodyTempC != null) {
            Spacer(modifier = Modifier.height(14.dp))
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Quick Tags (optional before saving)",
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateMuted
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SymptomTag.entries.forEach { tag ->
                        val active = tag in pendingTags
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (active) ElectricBlue else PureBlack.copy(alpha = 0.55f))
                                .border(
                                    1.dp,
                                    if (active) CyanGlow else BlueBorder,
                                    RoundedCornerShape(50)
                                )
                                .clickable { onToggleTag(tag) }
                                .padding(horizontal = 11.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = tag.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) PureWhite else SlateLight
                            )
                        }
                    }
                }

                if (uiState.basalTrackingEnabled) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                            .clickable { onBasalChanged(!markAsBasal) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = markAsBasal,
                            onCheckedChange = onBasalChanged,
                            colors = CheckboxDefaults.colors(
                                checkedColor = ElectricBlue,
                                uncheckedColor = BlueBorder,
                                checkmarkColor = PureWhite
                            )
                        )
                        Text(
                            text = "Mark as waking Basal (BBT) reading",
                            style = MaterialTheme.typography.bodyMedium,
                            color = IceBlue
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (sensorState is Ntag5SensorState.NfcDisabled) {
            Button(
                onClick = onOpenNfcSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricBlue,
                    contentColor = PureWhite
                )
            ) {
                Icon(Icons.Outlined.Nfc, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Open NFC Settings", fontWeight = FontWeight.SemiBold)
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        // Save Reading + Manual Entry Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onSaveLiveReading,
                enabled = bodyTempC != null,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricBlue,
                    contentColor = PureWhite,
                    disabledContainerColor = MidnightCardElevated,
                    disabledContentColor = SlateMuted
                )
            ) {
                Icon(
                    imageVector = Icons.Outlined.Save,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Save Reading", fontWeight = FontWeight.SemiBold)
            }

            OutlinedButton(
                onClick = onOpenManualDialog,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, CyanGlow.copy(alpha = 0.65f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = IceBlue)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Manual Entry", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun PatchLocationCard(
    selectedLocation: BodyTempLocation,
    autoSaveOnScan: Boolean,
    onLocationSelected: (BodyTempLocation) -> Unit,
    onAutoSaveChanged: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MidnightCard)
            .border(1.dp, BlueBorder, RoundedCornerShape(20.dp))
            .padding(16.dp)
    ) {
        Text(
            text = "Patch Wear Location",
            style = MaterialTheme.typography.titleMedium,
            color = PureWhite
        )
        Text(
            text = "Applies the NTAG 5 / BeUno body temperature estimation curve",
            style = MaterialTheme.typography.bodyMedium,
            color = SlateLight
        )
        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BodyTempLocation.entries.forEach { loc ->
                val selected = loc == selectedLocation
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) ElectricBlue else PureBlack.copy(alpha = 0.55f))
                        .border(
                            width = 1.dp,
                            color = if (selected) CyanGlow else BlueBorder,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { onLocationSelected(loc) }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = loc.displayName,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) PureWhite else SlateLight,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = BlueBorderSubtle)
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Auto-save on NFC tap",
                    style = MaterialTheme.typography.titleMedium,
                    color = PureWhite
                )
                Text(
                    text = "Automatically store first reading each time a patch is scanned",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateLight
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
                checked = autoSaveOnScan,
                onCheckedChange = onAutoSaveChanged,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = PureWhite,
                    checkedTrackColor = ElectricBlue,
                    uncheckedThumbColor = SlateLight,
                    uncheckedTrackColor = PureBlack,
                    uncheckedBorderColor = BlueBorder
                )
            )
        }
    }
}

@Composable
private fun RecentTrendPreviewCard(
    recordsAsc: List<TemperatureRecord>,
    unit: TemperatureUnit,
    onOpenHistory: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Recent Trend",
                style = MaterialTheme.typography.titleMedium,
                color = PureWhite
            )
            TextButton(onClick = onOpenHistory) {
                Text("Full Diagram", color = CyanGlow, fontWeight = FontWeight.SemiBold)
            }
        }
        TemperatureHistoryChart(
            recordsAsc = recordsAsc,
            unit = unit,
            chartHeight = 145.dp,
            interactive = false
        )
    }
}

@Composable
private fun HistoryScreen(
    uiState: BioTempUiState,
    onRangeSelected: (HistoryRange) -> Unit,
    onOpenManualDialog: () -> Unit,
    onDeleteRecord: (TemperatureRecord) -> Unit,
    onRequestClearAll: () -> Unit,
    onExportPdf: () -> Unit,
    onExportCsv: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Range selector + export/clear actions
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HistoryRange.entries.forEach { range ->
                        val selected = range == uiState.selectedRange
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) ElectricBlue else MidnightCard)
                                .border(
                                    width = 1.dp,
                                    color = if (selected) CyanGlow else BlueBorder,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { onRangeSelected(range) }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = range.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) PureWhite else SlateLight
                            )
                        }
                    }
                }

                if (uiState.allRecordsDesc.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onExportPdf) {
                            Icon(
                                imageVector = Icons.Outlined.Description,
                                contentDescription = "Share PDF Report",
                                tint = CyanGlow
                            )
                        }
                        IconButton(onClick = onExportCsv) {
                            Icon(
                                imageVector = Icons.Outlined.TableChart,
                                contentDescription = "Export CSV",
                                tint = IceBlue
                            )
                        }
                        IconButton(onClick = onRequestClearAll) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteSweep,
                                contentDescription = "Clear history",
                                tint = SlateLight
                            )
                        }
                    }
                }
            }
        }

        // Min / Avg / Max summary cards
        item {
            val stats = uiState.stats
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatCard(
                    label = "Average",
                    value = stats?.let { uiState.unit.format(it.avgCelsius, decimals = 2) } ?: "—",
                    accent = CyanGlow,
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    label = "Lowest",
                    value = stats?.let { uiState.unit.format(it.minCelsius, decimals = 2) } ?: "—",
                    accent = TempCoolBlue,
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    label = "Highest",
                    value = stats?.let { uiState.unit.format(it.maxCelsius, decimals = 2) } ?: "—",
                    accent = IceBlue,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Interactive Diagram with slow curve-following blue dot animation
        item {
            TemperatureHistoryChart(
                recordsAsc = uiState.filteredRecordsAsc,
                unit = uiState.unit,
                chartHeight = 220.dp,
                interactive = true
            )
        }

        // Saved entries header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Saved Readings (${uiState.filteredRecordsDesc.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = PureWhite
                )
                OutlinedButton(
                    onClick = onOpenManualDialog,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ElectricBlue),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CyanGlow)
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Entry", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        if (uiState.filteredRecordsDesc.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MidnightCard)
                        .border(1.dp, BlueBorderSubtle, RoundedCornerShape(16.dp))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No readings in this time window.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateLight
                    )
                }
            }
        } else {
            items(uiState.filteredRecordsDesc, key = { it.id }) { record ->
                TemperatureRecordRow(
                    record = record,
                    unit = uiState.unit,
                    onDelete = { onDeleteRecord(record) }
                )
            }
        }
    }
}

@Composable
private fun StatCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MidnightCard)
            .border(1.dp, BlueBorder, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = accent
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = PureWhite,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TemperatureRecordRow(
    record: TemperatureRecord,
    unit: TemperatureUnit,
    onDelete: () -> Unit
) {
    val statusColor = temperatureStatusColor(record.bodyTempCelsius)
    val altUnit = if (unit == TemperatureUnit.CELSIUS) {
        TemperatureUnit.FAHRENHEIT
    } else {
        TemperatureUnit.CELSIUS
    }
    val daySlot = DaySlot.fromTimestamp(record.timestampMillis)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MidnightCard)
            .border(1.dp, BlueBorderSubtle, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(statusColor)
        )
        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = unit.format(record.bodyTempCelsius, decimals = 2),
                    style = MaterialTheme.typography.titleLarge,
                    color = PureWhite
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = altUnit.format(record.bodyTempCelsius, decimals = 1),
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateMuted
                )
            }

            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = "${formatRecordTimestamp(record.timestampMillis)} • ${daySlot.label}",
                style = MaterialTheme.typography.bodyMedium,
                color = SlateLight
            )

            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                TagBadge(
                    text = if (record.isNfcReading) "NTAG 5" else "Manual",
                    color = if (record.isNfcReading) IceBlue else SlateLight
                )
                TagBadge(
                    text = record.bodyTempLocation.displayName,
                    color = CyanGlow
                )
                if (record.isBasalMorning) {
                    TagBadge(text = "Basal", color = TempCoolBlue)
                }
                record.symptomTags.forEach { tag ->
                    val tagColor = when {
                        tag.isPositive -> TempNormalCyan
                        tag.isMedication -> IceBlue
                        else -> TempElevatedAmber
                    }
                    TagBadge(text = tag.label, color = tagColor)
                }
                record.skinTempCelsius?.let { skin ->
                    Text(
                        text = "Skin ${unit.format(skin, decimals = 1)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateMuted,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                }
            }

            if (record.note.isNotBlank()) {
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = record.note,
                    style = MaterialTheme.typography.bodyMedium,
                    color = IceBlue
                )
            }
        }

        IconButton(onClick = onDelete) {
            Icon(
                imageVector = Icons.Outlined.Delete,
                contentDescription = "Delete reading from ${formatRecordTimestamp(record.timestampMillis)}",
                tint = SlateMuted
            )
        }
    }
}

@Composable
private fun TagBadge(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.16f))
            .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = color
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ManualTemperatureDialog(
    unit: TemperatureUnit,
    defaultLocation: BodyTempLocation,
    basalTrackingEnabled: Boolean,
    onDismiss: () -> Unit,
    onSave: (Float, BodyTempLocation, String, Set<SymptomTag>, Boolean) -> Unit
) {
    val defaultText = if (unit == TemperatureUnit.CELSIUS) "36.8" else "98.2"
    var tempText by remember(unit) { mutableStateOf(defaultText) }
    var location by remember(defaultLocation) { mutableStateOf(defaultLocation) }
    var selectedTags by remember { mutableStateOf(emptySet<SymptomTag>()) }
    var isBasal by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }

    val parsed = tempText.replace(',', '.').toFloatOrNull()
    val minAllowed = if (unit == TemperatureUnit.CELSIUS) 25.0f else 77.0f
    val maxAllowed = if (unit == TemperatureUnit.CELSIUS) 45.0f else 113.0f
    val isValid = parsed != null && parsed in minAllowed..maxAllowed

    val altUnit = if (unit == TemperatureUnit.CELSIUS) {
        TemperatureUnit.FAHRENHEIT
    } else {
        TemperatureUnit.CELSIUS
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MidnightCard,
        titleContentColor = PureWhite,
        textContentColor = SlateLight,
        title = { Text("Log Body Temperature") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = tempText,
                    onValueChange = { tempText = it },
                    label = { Text("Temperature (${unit.symbol})") },
                    singleLine = true,
                    isError = tempText.isNotBlank() && !isValid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    supportingText = {
                        if (parsed != null && isValid) {
                            val celsius = unit.toCelsius(parsed)
                            Text(
                                text = "Equivalent: ${altUnit.format(celsius, decimals = 2)}",
                                color = CyanGlow
                            )
                        } else {
                            Text(
                                text = "Enter a value between ${minAllowed.toInt()} and ${maxAllowed.toInt()} ${unit.symbol}",
                                color = TempElevatedAmber
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyanGlow,
                        unfocusedBorderColor = BlueBorder,
                        focusedTextColor = PureWhite,
                        unfocusedTextColor = PureWhite,
                        focusedLabelColor = CyanGlow,
                        unfocusedLabelColor = SlateLight
                    )
                )

                Text(
                    text = "Location",
                    style = MaterialTheme.typography.labelLarge,
                    color = SlateLight
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BodyTempLocation.entries.forEach { loc ->
                        val selected = loc == location
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) ElectricBlue else PureBlack)
                                .border(
                                    1.dp,
                                    if (selected) CyanGlow else BlueBorder,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { location = loc }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = loc.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) PureWhite else SlateLight,
                                maxLines = 1
                            )
                        }
                    }
                }

                Text(
                    text = "Symptoms & Medication (optional)",
                    style = MaterialTheme.typography.labelLarge,
                    color = SlateLight
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SymptomTag.entries.forEach { tag ->
                        val active = tag in selectedTags
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (active) ElectricBlue else PureBlack)
                                .border(
                                    1.dp,
                                    if (active) CyanGlow else BlueBorder,
                                    RoundedCornerShape(50)
                                )
                                .clickable {
                                    selectedTags = if (active) selectedTags - tag else selectedTags + tag
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = tag.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) PureWhite else SlateLight
                            )
                        }
                    }
                }

                if (basalTrackingEnabled) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isBasal = !isBasal },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = isBasal,
                            onCheckedChange = { isBasal = it },
                            colors = CheckboxDefaults.colors(
                                checkedColor = ElectricBlue,
                                uncheckedColor = BlueBorder,
                                checkmarkColor = PureWhite
                            )
                        )
                        Text(
                            text = "Waking Basal (BBT) reading",
                            style = MaterialTheme.typography.bodyMedium,
                            color = IceBlue
                        )
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyanGlow,
                        unfocusedBorderColor = BlueBorder,
                        focusedTextColor = PureWhite,
                        unfocusedTextColor = PureWhite,
                        focusedLabelColor = CyanGlow,
                        unfocusedLabelColor = SlateLight
                    )
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (parsed != null && isValid) onSave(parsed, location, note, selectedTags, isBasal) },
                enabled = isValid,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricBlue,
                    contentColor = PureWhite
                )
            ) {
                Text("Save", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = SlateLight)
            }
        }
    )
}

private fun temperatureStatusColor(celsius: Float): Color = when {
    celsius < 36.0f -> TempCoolBlue
    celsius <= 37.5f -> TempNormalCyan
    celsius < 38.2f -> TempElevatedAmber
    else -> TempFeverRed
}

private fun formatRecordTimestamp(timestampMillis: Long): String {
    return SimpleDateFormat("MMM d, yyyy · HH:mm", Locale.getDefault()).format(Date(timestampMillis))
}

private fun previewSampleRecords(): List<TemperatureRecord> {
    val now = 1_765_740_000_000L
    val hour = 3_600_000L
    return listOf(
        TemperatureRecord(1, now - 42 * hour, 36.45f, 34.05f, BodyTempLocation.ARM.name, "E0040150A1B2C3D4", isBasalMorning = true),
        TemperatureRecord(2, now - 36 * hour, 36.82f, 34.40f, BodyTempLocation.ARM.name, "E0040150A1B2C3D4"),
        TemperatureRecord(3, now - 30 * hour, 36.96f, 34.55f, BodyTempLocation.CHEST.name, "E0040150A1B2C3D4"),
        TemperatureRecord(4, now - 18 * hour, 36.52f, 34.12f, BodyTempLocation.ARM.name, "E0040150A1B2C3D4", tags = SymptomTag.FEELING_GOOD.name, isBasalMorning = true),
        TemperatureRecord(5, now - 10 * hour, 37.18f, 34.82f, BodyTempLocation.CHEST.name, "E0040150A1B2C3D4", tags = SymptomTag.WORKOUT.name, note = "After walk"),
        TemperatureRecord(6, now - 2 * hour, 36.88f, 34.48f, BodyTempLocation.ARM.name, "E0040150A1B2C3D4")
    )
}

@Preview(name = "BioTemp Measure (Live NTAG5)", showSystemUi = true)
@Composable
private fun BioTempMeasurePreview() {
    val samplesAsc = previewSampleRecords()
    val samplesDesc = samplesAsc.asReversed()
    val state = BioTempUiState(
        sensorState = Ntag5SensorState.Reading(
            tagId = "E0040150A1B2C3D4",
            skinTempCelsius = 34.45f,
            timestampMillis = 1_765_740_000_000L
        ),
        unit = TemperatureUnit.CELSIUS,
        location = BodyTempLocation.ARM,
        allRecordsDesc = samplesDesc,
        filteredRecordsAsc = samplesAsc,
        filteredRecordsDesc = samplesDesc,
        stats = TemperatureStats(36.45f, 36.80f, 37.18f, samplesAsc.size),
        wellness = WellnessAnalytics.analyze(samplesDesc, nowMillis = 1_765_740_000_000L)
    )
    BioTempTheme {
        BioTempScreenContent(
            uiState = state,
            snackbarHostState = remember { SnackbarHostState() },
            onUnitSelected = {},
            onLocationSelected = {},
            onAutoSaveChanged = {},
            onBasalTrackingChanged = {},
            onToggleReminders = {},
            onReminderTimeChanged = { _, _ -> },
            onSaveLiveReading = { _, _ -> },
            onSaveManualReading = { _, _, _, _, _ -> },
            onRangeSelected = {},
            onDeleteRecord = {},
            onClearAllHistory = {},
            onExportPdf = {},
            onExportCsv = {},
            onOpenNfcSettings = {},
            initialTab = BioTempTab.MEASURE
        )
    }
}

@Preview(name = "BioTemp Insights", showSystemUi = true)
@Composable
private fun BioTempInsightsPreview() {
    val samplesAsc = previewSampleRecords()
    val samplesDesc = samplesAsc.asReversed()
    val state = BioTempUiState(
        unit = TemperatureUnit.CELSIUS,
        basalTrackingEnabled = true,
        allRecordsDesc = samplesDesc,
        filteredRecordsAsc = samplesAsc,
        filteredRecordsDesc = samplesDesc,
        stats = TemperatureStats(36.45f, 36.80f, 37.18f, samplesAsc.size),
        wellness = WellnessAnalytics.analyze(samplesDesc, nowMillis = 1_765_740_000_000L)
    )
    BioTempTheme {
        BioTempScreenContent(
            uiState = state,
            snackbarHostState = remember { SnackbarHostState() },
            onUnitSelected = {},
            onLocationSelected = {},
            onAutoSaveChanged = {},
            onBasalTrackingChanged = {},
            onToggleReminders = {},
            onReminderTimeChanged = { _, _ -> },
            onSaveLiveReading = { _, _ -> },
            onSaveManualReading = { _, _, _, _, _ -> },
            onRangeSelected = {},
            onDeleteRecord = {},
            onClearAllHistory = {},
            onExportPdf = {},
            onExportCsv = {},
            onOpenNfcSettings = {},
            initialTab = BioTempTab.INSIGHTS
        )
    }
}

@Preview(name = "BioTemp History Diagram (°F)", showSystemUi = true)
@Composable
private fun BioTempHistoryPreview() {
    val samplesAsc = previewSampleRecords()
    val samplesDesc = samplesAsc.asReversed()
    val state = BioTempUiState(
        sensorState = Ntag5SensorState.WaitingForTag,
        unit = TemperatureUnit.FAHRENHEIT,
        location = BodyTempLocation.ARM,
        allRecordsDesc = samplesDesc,
        filteredRecordsAsc = samplesAsc,
        filteredRecordsDesc = samplesDesc,
        stats = TemperatureStats(36.45f, 36.80f, 37.18f, samplesAsc.size),
        wellness = WellnessAnalytics.analyze(samplesDesc, nowMillis = 1_765_740_000_000L)
    )
    BioTempTheme {
        BioTempScreenContent(
            uiState = state,
            snackbarHostState = remember { SnackbarHostState() },
            onUnitSelected = {},
            onLocationSelected = {},
            onAutoSaveChanged = {},
            onBasalTrackingChanged = {},
            onToggleReminders = {},
            onReminderTimeChanged = { _, _ -> },
            onSaveLiveReading = { _, _ -> },
            onSaveManualReading = { _, _, _, _, _ -> },
            onRangeSelected = {},
            onDeleteRecord = {},
            onClearAllHistory = {},
            onExportPdf = {},
            onExportCsv = {},
            onOpenNfcSettings = {},
            initialTab = BioTempTab.HISTORY
        )
    }
}
