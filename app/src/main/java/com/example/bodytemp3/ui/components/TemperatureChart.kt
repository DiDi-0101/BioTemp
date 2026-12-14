package com.example.bodytemp3.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.bodytemp3.data.TemperatureRecord
import com.example.bodytemp3.nfc.TemperatureUnit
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

@Composable
fun TemperatureHistoryChart(
    recordsAsc: List<TemperatureRecord>,
    unit: TemperatureUnit,
    modifier: Modifier = Modifier,
    chartHeight: Dp = 220.dp,
    interactive: Boolean = true
) {
    var selectedIndex by remember(recordsAsc) { mutableStateOf<Int?>(null) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MidnightCard)
            .border(1.dp, BlueBorder, RoundedCornerShape(20.dp))
            .padding(16.dp)
    ) {
        if (recordsAsc.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(chartHeight),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "No temperature history yet",
                        style = MaterialTheme.typography.titleMedium,
                        color = IceBlue
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Scan an NTAG 5 patch or log a reading to plot your diagram.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateLight
                    )
                }
            }
            return
        }

        val values = remember(recordsAsc, unit) {
            recordsAsc.map { unit.fromCelsius(it.bodyTempCelsius) }
        }

        // Slow continuous tracer phase (0..1 over 6 seconds).
        // Read inside Canvas draw scope only so animation never triggers recompositions.
        val infiniteTransition = rememberInfiniteTransition(label = "chartDotTracer")
        val tracerCycleState = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 6000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "tracerCycle"
        )

        val linePath = remember { Path() }
        val fillPath = remember { Path() }
        val trailPath = remember { Path() }
        val pathMeasure = remember { PathMeasure() }

        // Compute clean Y-axis bounds with padding
        val minVal = values.min()
        val maxVal = values.max()
        val normalLow = unit.fromCelsius(36.5f)
        val normalHigh = unit.fromCelsius(37.5f)
        val normalMid = unit.fromCelsius(37.0f)

        val step = if (unit == TemperatureUnit.CELSIUS) 0.5f else 1.0f
        val rawMin = minOf(minVal, normalLow) - step
        val rawMax = maxOf(maxVal, normalHigh) + step
        val yMin = floor(rawMin / step) * step
        val yMax = ceil(rawMax / step) * step
        val ySpan = (yMax - yMin).coerceAtLeast(step * 2f)

        // Interactive inspected point header
        val inspectedIndex = selectedIndex?.coerceIn(0, recordsAsc.lastIndex)
        if (interactive) {
            val shownRecord = inspectedIndex?.let { recordsAsc[it] } ?: recordsAsc.last()
            val isInspected = inspectedIndex != null
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MidnightCardElevated)
                    .border(1.dp, BlueBorderSubtle, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (isInspected) "Selected Point" else "Latest Reading",
                        style = MaterialTheme.typography.labelMedium,
                        color = CyanGlow
                    )
                    Text(
                        text = formatChartFullTimestamp(shownRecord.timestampMillis),
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateLight
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = unit.format(shownRecord.bodyTempCelsius, decimals = 2),
                        style = MaterialTheme.typography.titleLarge,
                        color = PureWhite,
                        fontWeight = FontWeight.Bold
                    )
                    val altUnit = if (unit == TemperatureUnit.CELSIUS) {
                        TemperatureUnit.FAHRENHEIT
                    } else {
                        TemperatureUnit.CELSIUS
                    }
                    Text(
                        text = altUnit.format(shownRecord.bodyTempCelsius, decimals = 1),
                        style = MaterialTheme.typography.labelMedium,
                        color = SlateMuted
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        val yTicks = remember(yMin, yMax) {
            val count = 4
            List(count) { idx ->
                yMax - (yMax - yMin) * (idx.toFloat() / (count - 1).toFloat())
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeight)
        ) {
            // Y-axis labels
            Column(
                modifier = Modifier
                    .padding(end = 8.dp, top = 2.dp, bottom = 2.dp)
                    .height(chartHeight),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                yTicks.forEach { tick ->
                    Text(
                        text = String.format(Locale.US, "%.1f°", tick),
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateMuted
                    )
                }
            }

            // Plot canvas
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (interactive) {
                                Modifier
                                    .pointerInput(recordsAsc) {
                                        detectTapGestures { offset ->
                                            selectedIndex = findNearestIndex(
                                                x = offset.x,
                                                width = size.width.toFloat(),
                                                recordsAsc = recordsAsc
                                            )
                                        }
                                    }
                                    .pointerInput(recordsAsc) {
                                        detectHorizontalDragGestures { change, _ ->
                                            change.consume()
                                            selectedIndex = findNearestIndex(
                                                x = change.position.x,
                                                width = size.width.toFloat(),
                                                recordsAsc = recordsAsc
                                            )
                                        }
                                    }
                            } else {
                                Modifier
                            }
                        )
                ) {
                    val padH = 10.dp.toPx()
                    val padV = 10.dp.toPx()
                    val plotW = (size.width - padH * 2f).coerceAtLeast(1f)
                    val plotH = (size.height - padV * 2f).coerceAtLeast(1f)

                    fun yForValue(v: Float): Float {
                        val norm = ((v - yMin) / ySpan).coerceIn(0f, 1f)
                        return padV + plotH * (1f - norm)
                    }

                    // Normal range band (36.5–37.5 °C)
                    val bandTop = yForValue(normalHigh)
                    val bandBottom = yForValue(normalLow)
                    drawRect(
                        color = ElectricBlue.copy(alpha = 0.08f),
                        topLeft = Offset(padH, bandTop),
                        size = Size(plotW, (bandBottom - bandTop).coerceAtLeast(1f))
                    )

                    // Horizontal grid lines
                    val gridSteps = 3
                    for (i in 0..gridSteps) {
                        val y = padV + plotH * (i.toFloat() / gridSteps.toFloat())
                        drawLine(
                            color = BlueBorderSubtle,
                            start = Offset(padH, y),
                            end = Offset(padH + plotW, y),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    // Dashed normal 37.0 °C / 98.6 °F reference line
                    val normalY = yForValue(normalMid)
                    drawLine(
                        color = CyanGlow.copy(alpha = 0.35f),
                        start = Offset(padH, normalY),
                        end = Offset(padH + plotW, normalY),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                    )

                    // Compute point positions
                    val points = computePlotPoints(recordsAsc, values, padH, plotW, ::yForValue)
                    val cycle = tracerCycleState.value

                    if (points.size >= 2) {
                        // Build smooth curve path
                        linePath.reset()
                        linePath.moveTo(points.first().x, points.first().y)
                        for (i in 0 until points.lastIndex) {
                            val p0 = points[i]
                            val p1 = points[i + 1]
                            val midX = (p0.x + p1.x) / 2f
                            linePath.cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                        }

                        // Area gradient fill under curve
                        fillPath.reset()
                        fillPath.addPath(linePath)
                        fillPath.lineTo(points.last().x, padV + plotH)
                        fillPath.lineTo(points.first().x, padV + plotH)
                        fillPath.close()

                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    BrightBlueAccent.copy(alpha = 0.45f),
                                    CyanGlow.copy(alpha = 0.16f),
                                    Color.Transparent
                                ),
                                startY = padV,
                                endY = padV + plotH
                            )
                        )

                        // Soft outer glow stroke
                        drawPath(
                            path = linePath,
                            color = BrightBlueAccent.copy(alpha = 0.35f),
                            style = Stroke(
                                width = 7.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )

                        // Crisp main curve
                        drawPath(
                            path = linePath,
                            brush = Brush.horizontalGradient(
                                colors = listOf(BrightBlueAccent, CyanGlow)
                            ),
                            style = Stroke(
                                width = 2.8.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }

                    // Draw vertical guide line for selected point
                    if (inspectedIndex != null && inspectedIndex in points.indices) {
                        val pt = points[inspectedIndex]
                        drawLine(
                            color = CyanGlow.copy(alpha = 0.55f),
                            start = Offset(pt.x, padV),
                            end = Offset(pt.x, padV + plotH),
                            strokeWidth = 1.2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                        )
                    }

                    // Draw data point nodes
                    points.forEachIndexed { index, pt ->
                        val isSelected = index == inspectedIndex
                        val radius = if (isSelected) 6.dp.toPx() else 3.6.dp.toPx()
                        if (isSelected) {
                            drawCircle(
                                color = CyanGlow.copy(alpha = 0.30f),
                                radius = 12.dp.toPx(),
                                center = pt
                            )
                        }
                        drawCircle(
                            color = if (isSelected) CyanGlow else ElectricBlue,
                            radius = radius,
                            center = pt
                        )
                        drawCircle(
                            color = if (isSelected) PureWhite else PureBlack,
                            radius = radius * 0.48f,
                            center = pt
                        )
                    }

                    // Animated slow blue dot following the curve to the latest measurement
                    if (points.size >= 2) {
                        pathMeasure.setPath(linePath, forceClosed = false)
                        val totalLength = pathMeasure.length
                        if (totalLength > 0f) {
                            val travelFraction = 0.78f
                            if (cycle <= travelFraction) {
                                // Smooth slow glide along curve from oldest to latest measurement
                                val travelProgress = (cycle / travelFraction).coerceIn(0f, 1f)
                                val currentDistance = totalLength * travelProgress
                                val dotPos = pathMeasure.getPosition(currentDistance)

                                // Fade in gently at the start of the path
                                val fadeIn = (travelProgress / 0.07f).coerceIn(0f, 1f)

                                // Short glowing blue tail along the curve right behind the dot
                                val trailLength = (totalLength * 0.14f).coerceAtMost(currentDistance)
                                if (trailLength > 1f) {
                                    trailPath.reset()
                                    pathMeasure.getSegment(
                                        startDistance = currentDistance - trailLength,
                                        stopDistance = currentDistance,
                                        destination = trailPath,
                                        startWithMoveTo = true
                                    )
                                    drawPath(
                                        path = trailPath,
                                        color = CyanGlow.copy(alpha = 0.55f * fadeIn),
                                        style = Stroke(
                                            width = 4.5.dp.toPx(),
                                            cap = StrokeCap.Round,
                                            join = StrokeJoin.Round
                                        )
                                    )
                                }

                                // Outer soft blue halo
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            BrightBlueAccent.copy(alpha = 0.70f * fadeIn),
                                            CyanGlow.copy(alpha = 0.28f * fadeIn),
                                            Color.Transparent
                                        ),
                                        center = dotPos,
                                        radius = 15.dp.toPx()
                                    ),
                                    radius = 15.dp.toPx(),
                                    center = dotPos
                                )

                                // Main blue dot + crisp luminous core
                                drawCircle(
                                    color = BrightBlueAccent.copy(alpha = fadeIn),
                                    radius = 5.4.dp.toPx(),
                                    center = dotPos
                                )
                                drawCircle(
                                    color = IceBlue.copy(alpha = fadeIn),
                                    radius = 2.4.dp.toPx(),
                                    center = dotPos
                                )
                            } else {
                                // Arrived at latest measurement: soft pulse ripple before looping
                                val pulseProgress = ((cycle - travelFraction) / (1f - travelFraction)).coerceIn(0f, 1f)
                                val latestPt = points.last()
                                val rippleRadius = (5.4f + 13f * pulseProgress).dp.toPx()
                                val rippleAlpha = (1f - pulseProgress) * 0.75f

                                drawCircle(
                                    color = CyanGlow.copy(alpha = rippleAlpha),
                                    radius = rippleRadius,
                                    center = latestPt,
                                    style = Stroke(width = 2.dp.toPx())
                                )
                                drawCircle(
                                    color = BrightBlueAccent.copy(alpha = (1f - pulseProgress * 0.7f)),
                                    radius = 5.4.dp.toPx(),
                                    center = latestPt
                                )
                                drawCircle(
                                    color = IceBlue.copy(alpha = (1f - pulseProgress * 0.7f)),
                                    radius = 2.4.dp.toPx(),
                                    center = latestPt
                                )
                            }
                        }
                    } else if (points.size == 1) {
                        val latestPt = points.first()
                        val rippleRadius = (5.4f + 12f * cycle).dp.toPx()
                        val rippleAlpha = (1f - cycle) * 0.65f
                        drawCircle(
                            color = CyanGlow.copy(alpha = rippleAlpha),
                            radius = rippleRadius,
                            center = latestPt,
                            style = Stroke(width = 2.dp.toPx())
                        )
                        drawCircle(
                            color = BrightBlueAccent,
                            radius = 5.2.dp.toPx(),
                            center = latestPt
                        )
                        drawCircle(
                            color = IceBlue,
                            radius = 2.2.dp.toPx(),
                            center = latestPt
                        )
                    }
                }
            }
        }

        // X-axis timestamp labels
        Spacer(modifier = Modifier.height(6.dp))
        val spanMillis = recordsAsc.last().timestampMillis - recordsAsc.first().timestampMillis
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 40.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatAxisTimestamp(recordsAsc.first().timestampMillis, spanMillis),
                style = MaterialTheme.typography.labelSmall,
                color = SlateMuted
            )
            if (recordsAsc.size >= 3) {
                val mid = recordsAsc[recordsAsc.size / 2]
                Text(
                    text = formatAxisTimestamp(mid.timestampMillis, spanMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateMuted
                )
            }
            if (recordsAsc.size >= 2) {
                Text(
                    text = formatAxisTimestamp(recordsAsc.last().timestampMillis, spanMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateMuted
                )
            }
        }

        // Legend for normal reference band
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val normalRangeLabel = if (unit == TemperatureUnit.CELSIUS) {
                "Normal zone: 36.5 – 37.5 °C"
            } else {
                "Normal zone: 97.7 – 99.5 °F"
            }
            Text(
                text = normalRangeLabel,
                style = MaterialTheme.typography.labelMedium,
                color = CyanGlow.copy(alpha = 0.8f)
            )
            if (interactive && recordsAsc.size > 1) {
                Text(
                    text = "Tap or drag to inspect",
                    style = MaterialTheme.typography.labelMedium,
                    color = SlateMuted
                )
            }
        }
    }
}

private fun computePlotPoints(
    recordsAsc: List<TemperatureRecord>,
    values: List<Float>,
    padH: Float,
    plotW: Float,
    yForValue: (Float) -> Float
): List<Offset> {
    if (recordsAsc.size == 1) {
        return listOf(Offset(padH + plotW / 2f, yForValue(values[0])))
    }
    val minT = recordsAsc.first().timestampMillis
    val maxT = recordsAsc.last().timestampMillis
    val tSpan = maxT - minT

    return recordsAsc.mapIndexed { idx, rec ->
        val xFraction = if (tSpan > 0L) {
            (rec.timestampMillis - minT).toFloat() / tSpan.toFloat()
        } else {
            idx.toFloat() / (recordsAsc.lastIndex).toFloat()
        }
        Offset(
            x = padH + plotW * xFraction.coerceIn(0f, 1f),
            y = yForValue(values[idx])
        )
    }
}

private fun findNearestIndex(
    x: Float,
    width: Float,
    recordsAsc: List<TemperatureRecord>
): Int {
    if (recordsAsc.size <= 1) return 0
    val minT = recordsAsc.first().timestampMillis
    val maxT = recordsAsc.last().timestampMillis
    val tSpan = maxT - minT
    val fraction = (x / width.coerceAtLeast(1f)).coerceIn(0f, 1f)

    var bestIndex = 0
    var bestDist = Float.MAX_VALUE
    recordsAsc.forEachIndexed { idx, rec ->
        val recFrac = if (tSpan > 0L) {
            (rec.timestampMillis - minT).toFloat() / tSpan.toFloat()
        } else {
            idx.toFloat() / recordsAsc.lastIndex.toFloat()
        }
        val dist = abs(recFrac - fraction)
        if (dist < bestDist) {
            bestDist = dist
            bestIndex = idx
        }
    }
    return bestIndex
}

private fun formatAxisTimestamp(timestampMillis: Long, spanMillis: Long): String {
    val pattern = if (spanMillis > 36L * 60L * 60L * 1000L) "MMM d" else "HH:mm"
    return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(timestampMillis))
}

private fun formatChartFullTimestamp(timestampMillis: Long): String {
    return SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(timestampMillis))
}
