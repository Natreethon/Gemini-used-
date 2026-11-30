package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.StackedBarChart
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DailyUsageBucket
import com.example.data.formatCompactTokens
import com.example.data.formatCurrency
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.PulseAmber
import com.example.ui.theme.PulseCyan
import com.example.ui.theme.PulseEmerald
import com.example.ui.theme.PulseIndigo
import kotlin.math.roundToInt

enum class TrendChartRange(val days: Int, val label: String) {
    DAYS_7(7, "7 วัน"),
    DAYS_14(14, "14 วัน"),
    DAYS_30(30, "30 วัน")
}

enum class TrendChartStyle(val label: String) {
    COMPOSED("Composed"),
    AREA("Area"),
    STACKED_BAR("Stacked Bar")
}

enum class TrendChartMetric(val label: String) {
    TOKENS("Tokens"),
    COST("ค่าใช้จ่าย"),
    REQUESTS("คำขอ API")
}

/**
 * Recharts-inspired interactive daily Gemini API usage trend visualization
 * built natively in Jetpack Compose Canvas with touch-scrub crosshair tooltips,
 * Cartesian grid, Y-axis scale ticks, Area / Stacked Bar / Composed modes,
 * interactive series legend, and 7D / 14D / 30D range switching.
 */
@Composable
fun DailyUsageTrendChart(
    allDailyBuckets30d: List<DailyUsageBucket>,
    currency: String,
    thbRate: Double,
    userEmail: String,
    scopeLabel: String,
    modifier: Modifier = Modifier,
    defaultRange: TrendChartRange = TrendChartRange.DAYS_7
) {
    var selectedRange by remember { mutableStateOf(defaultRange) }
    var chartStyle by remember { mutableStateOf(TrendChartStyle.COMPOSED) }
    var chartMetric by remember { mutableStateOf(TrendChartMetric.TOKENS) }
    var showInputSeries by remember { mutableStateOf(true) }
    var showOutputSeries by remember { mutableStateOf(true) }
    var showTrendOverlay by remember { mutableStateOf(true) }

    val visibleBuckets = remember(allDailyBuckets30d, selectedRange) {
        allDailyBuckets30d.takeLast(selectedRange.days)
    }

    var activeIndex by remember { mutableIntStateOf((visibleBuckets.size - 1).coerceAtLeast(0)) }
    LaunchedEffect(visibleBuckets.size) {
        activeIndex = (visibleBuckets.size - 1).coerceAtLeast(0)
    }

    val safeIndex = activeIndex.coerceIn(0, (visibleBuckets.size - 1).coerceAtLeast(0))
    val activeBucket = visibleBuckets.getOrNull(safeIndex)

    val seriesTotals = remember(visibleBuckets, chartMetric, showInputSeries, showOutputSeries) {
        visibleBuckets.map { bucket ->
            when (chartMetric) {
                TrendChartMetric.TOKENS -> {
                    val inTok = if (showInputSeries) bucket.inputTokens else 0L
                    val outTok = if (showOutputSeries) bucket.outputTokens else 0L
                    (inTok + outTok).toDouble()
                }
                TrendChartMetric.COST -> bucket.costUsd
                TrendChartMetric.REQUESTS -> bucket.requestCount.toDouble()
            }
        }
    }

    val maxVal = (seriesTotals.maxOrNull() ?: 0.0).coerceAtLeast(1e-6)
    val hasAnyData = seriesTotals.any { it > 0.0 }
    val totalPeriodTokens = visibleBuckets.sumOf { bucket ->
        val inTok = if (showInputSeries) bucket.inputTokens else 0L
        val outTok = if (showOutputSeries) bucket.outputTokens else 0L
        if (showInputSeries && showOutputSeries) bucket.totalTokens else (inTok + outTok)
    }
    val totalPeriodCost = visibleBuckets.sumOf { it.costUsd }
    val totalPeriodRequests = visibleBuckets.sumOf { it.requestCount }

    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("daily_usage_trend_chart"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AutoGraph,
                            contentDescription = "แนวโน้มการใช้งานรายวัน",
                            tint = PulseCyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "แนวโน้ม Gemini API รายวัน",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Text(
                        text = "$scopeLabel • $userEmail",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }

                // Period summary badge
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = PulseCyan.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = when (chartMetric) {
                            TrendChartMetric.TOKENS -> "${formatCompactTokens(totalPeriodTokens)} tok"
                            TrendChartMetric.COST -> formatCurrency(totalPeriodCost, currency, thbRate)
                            TrendChartMetric.REQUESTS -> "$totalPeriodRequests req"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = PulseCyan,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // Range + Metric + Chart Type Controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TrendChartRange.entries.forEach { range ->
                    FilterChip(
                        selected = selectedRange == range,
                        onClick = { selectedRange = range },
                        label = { Text(range.label) },
                        modifier = Modifier.testTag("chart_range_${range.days}d")
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                TrendChartStyle.entries.forEach { style ->
                    val icon = when (style) {
                        TrendChartStyle.COMPOSED -> Icons.Rounded.BarChart
                        TrendChartStyle.AREA -> Icons.Rounded.ShowChart
                        TrendChartStyle.STACKED_BAR -> Icons.Rounded.StackedBarChart
                    }
                    FilterChip(
                        selected = chartStyle == style,
                        onClick = { chartStyle = style },
                        leadingIcon = {
                            Icon(
                                imageVector = icon,
                                contentDescription = style.label,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = { Text(style.label) },
                        modifier = Modifier.testTag("chart_style_${style.name.lowercase()}")
                    )
                }
            }

            // Metric switcher row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TrendChartMetric.entries.forEach { metric ->
                    val selected = chartMetric == metric
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        border = BorderStroke(
                            1.dp,
                            if (selected) PulseCyan else Color.Transparent
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { chartMetric = metric }
                            .testTag("chart_metric_${metric.name.lowercase()}")
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = metric.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) PulseCyan else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Recharts-style Interactive Floating Tooltip Card for active scrubbed day
            if (activeBucket != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF0A1324),
                    border = BorderStroke(1.dp, PulseCyan.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "วันที่ ${activeBucket.dayKey}",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                                color = PulseCyan
                            )
                            Text(
                                text = "In ${formatCompactTokens(activeBucket.inputTokens)} • Out ${formatCompactTokens(activeBucket.outputTokens)} • ${activeBucket.requestCount} req",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${formatCompactTokens(activeBucket.totalTokens)} tok",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = formatCurrency(activeBucket.costUsd, currency, thbRate),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = PulseEmerald
                            )
                        }
                    }
                }
            }

            // Main Interactive Canvas Chart with Y-Axis ticks + CartesianGrid + Touch Scrubbing
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(196.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Y-Axis Ticks Column (Recharts YAxis)
                Column(
                    modifier = Modifier
                        .width(44.dp)
                        .height(180.dp)
                        .padding(end = 6.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End
                ) {
                    listOf(1.0, 0.66, 0.33, 0.0).forEach { factor ->
                        val tickVal = if (!hasAnyData) 0.0 else maxVal * factor
                        val tickText = when (chartMetric) {
                            TrendChartMetric.TOKENS -> formatCompactTokens(tickVal.toLong())
                            TrendChartMetric.COST -> formatCurrency(tickVal, currency, thbRate)
                            TrendChartMetric.REQUESTS -> tickVal.roundToInt().toString()
                        }
                        Text(
                            text = tickText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                fontFamily = MonoFontFamily
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }

                // Chart Plot Area
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .onSizeChanged { canvasSize = it }
                        .pointerInput(visibleBuckets.size) {
                            detectTapGestures { offset ->
                                if (visibleBuckets.isNotEmpty() && canvasSize.width > 0) {
                                    val idx = ((offset.x / canvasSize.width.toFloat()) * visibleBuckets.size)
                                        .toInt()
                                        .coerceIn(0, visibleBuckets.lastIndex)
                                    activeIndex = idx
                                }
                            }
                        }
                        .pointerInput(visibleBuckets.size) {
                            detectHorizontalDragGestures { change, _ ->
                                change.consume()
                                if (visibleBuckets.isNotEmpty() && canvasSize.width > 0) {
                                    val idx = ((change.position.x / canvasSize.width.toFloat()) * visibleBuckets.size)
                                        .toInt()
                                        .coerceIn(0, visibleBuckets.lastIndex)
                                    activeIndex = idx
                                }
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val count = visibleBuckets.size.coerceAtLeast(1)
                        val topPad = 12.dp.toPx()
                        val bottomPad = 10.dp.toPx()
                        val usableHeight = (size.height - topPad - bottomPad).coerceAtLeast(16f)
                        val slotWidth = size.width / count
                        val dashedEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)

                        // CartesianGrid horizontal dashed lines
                        for (line in 0..3) {
                            val y = topPad + (usableHeight * (line / 3f))
                            drawLine(
                                color = Color(0xFF1E293B),
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = 1.dp.toPx(),
                                pathEffect = if (line == 3) null else dashedEffect
                            )
                        }

                        // Active vertical crosshair cursor (Recharts Tooltip cursor)
                        val activeCenterX = slotWidth * safeIndex + slotWidth / 2f
                        drawLine(
                            color = PulseCyan.copy(alpha = 0.5f),
                            start = Offset(activeCenterX, topPad),
                            end = Offset(activeCenterX, topPad + usableHeight),
                            strokeWidth = 1.5.dp.toPx(),
                            pathEffect = dashedEffect
                        )

                        val barWidth = (slotWidth * 0.54f).coerceIn(5.dp.toPx(), 28.dp.toPx())
                        val points = mutableListOf<Offset>()

                        visibleBuckets.forEachIndexed { idx, bucket ->
                            val value = seriesTotals[idx]
                            val ratio = if (!hasAnyData) 0f else (value / maxVal).toFloat().coerceIn(0f, 1f)
                            val centerX = slotWidth * idx + slotWidth / 2f
                            val yPoint = topPad + usableHeight * (1f - ratio)
                            points.add(Offset(centerX, yPoint))

                            val isSelected = idx == safeIndex

                            if (chartStyle == TrendChartStyle.COMPOSED || chartStyle == TrendChartStyle.STACKED_BAR) {
                                val totalBarHeight = (usableHeight * ratio)
                                    .coerceAtLeast(if (value > 0.0) 4.dp.toPx() else 2.dp.toPx())
                                val barLeft = centerX - barWidth / 2f
                                val barTop = topPad + (usableHeight - totalBarHeight)

                                if (chartMetric == TrendChartMetric.TOKENS &&
                                    chartStyle == TrendChartStyle.STACKED_BAR &&
                                    bucket.totalTokens > 0L
                                ) {
                                    // Stacked Input (Cyan) + Output (Indigo) bars
                                    val inRatio = if (showInputSeries) {
                                        (bucket.inputTokens.toDouble() / maxVal).toFloat().coerceIn(0f, 1f)
                                    } else 0f
                                    val outRatio = if (showOutputSeries) {
                                        (bucket.outputTokens.toDouble() / maxVal).toFloat().coerceIn(0f, 1f)
                                    } else 0f

                                    val inHeight = usableHeight * inRatio
                                    val outHeight = usableHeight * outRatio
                                    val bottomY = topPad + usableHeight

                                    if (inHeight > 0f) {
                                        drawRoundRect(
                                            color = if (isSelected) PulseCyan else PulseCyan.copy(alpha = 0.62f),
                                            topLeft = Offset(barLeft, bottomY - inHeight),
                                            size = Size(barWidth, inHeight),
                                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                                        )
                                    }
                                    if (outHeight > 0f) {
                                        drawRoundRect(
                                            color = if (isSelected) PulseIndigo else PulseIndigo.copy(alpha = 0.72f),
                                            topLeft = Offset(barLeft, bottomY - inHeight - outHeight),
                                            size = Size(barWidth, outHeight),
                                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                                        )
                                    }
                                } else {
                                    val brush = if (isSelected) {
                                        Brush.verticalGradient(listOf(PulseCyan, PulseIndigo))
                                    } else {
                                        Brush.verticalGradient(
                                            listOf(
                                                PulseCyan.copy(alpha = 0.52f),
                                                PulseIndigo.copy(alpha = 0.22f)
                                            )
                                        )
                                    }
                                    drawRoundRect(
                                        brush = brush,
                                        topLeft = Offset(barLeft, barTop),
                                        size = Size(barWidth, totalBarHeight),
                                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                                    )
                                }
                            }
                        }

                        // Smooth Bezier Area / Line Overlay (Recharts AreaChart / ComposedChart)
                        if (points.size >= 2 && (chartStyle == TrendChartStyle.AREA || (chartStyle == TrendChartStyle.COMPOSED && showTrendOverlay))) {
                            val linePath = Path().apply {
                                moveTo(points.first().x, points.first().y)
                                for (i in 0 until points.lastIndex) {
                                    val p0 = points[i]
                                    val p1 = points[i + 1]
                                    val midX = (p0.x + p1.x) / 2f
                                    cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                                }
                            }

                            if (chartStyle == TrendChartStyle.AREA) {
                                val fillPath = Path().apply {
                                    addPath(linePath)
                                    lineTo(points.last().x, topPad + usableHeight)
                                    lineTo(points.first().x, topPad + usableHeight)
                                    close()
                                }
                                drawPath(
                                    path = fillPath,
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            PulseCyan.copy(alpha = 0.36f),
                                            PulseIndigo.copy(alpha = 0.04f)
                                        ),
                                        startY = topPad,
                                        endY = topPad + usableHeight
                                    )
                                )
                            }

                            val strokeColor = if (chartStyle == TrendChartStyle.AREA) PulseCyan else PulseEmerald
                            drawPath(
                                path = linePath,
                                color = strokeColor,
                                style = Stroke(
                                    width = 2.4.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )

                            // Data dots (show all on 7D/14D, highlight active on 30D)
                            points.forEachIndexed { idx, pt ->
                                if (idx == safeIndex) {
                                    drawCircle(
                                        color = strokeColor.copy(alpha = 0.28f),
                                        radius = 9.dp.toPx(),
                                        center = pt
                                    )
                                    drawCircle(
                                        color = Color.White,
                                        radius = 4.5.dp.toPx(),
                                        center = pt
                                    )
                                } else if (count <= 14 && hasAnyData) {
                                    drawCircle(
                                        color = strokeColor,
                                        radius = 2.8.dp.toPx(),
                                        center = pt
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // X-Axis Labels Row (Recharts XAxis)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 44.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val labelStep = when {
                    visibleBuckets.size <= 7 -> 1
                    visibleBuckets.size <= 14 -> 2
                    else -> 5
                }
                visibleBuckets.forEachIndexed { idx, bucket ->
                    val showLabel = idx % labelStep == 0 || idx == visibleBuckets.lastIndex
                    if (showLabel) {
                        val isSelected = idx == safeIndex
                        Text(
                            text = bucket.shortLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontFamily = MonoFontFamily,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            ),
                            color = if (isSelected) PulseCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { activeIndex = idx }
                                .padding(horizontal = 3.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Interactive Series Legend (Recharts Legend)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (chartMetric == TrendChartMetric.TOKENS) {
                    ChartLegendToggle(
                        label = "Input Tokens",
                        color = PulseCyan,
                        enabled = showInputSeries,
                        onClick = {
                            if (showOutputSeries || !showInputSeries) {
                                showInputSeries = !showInputSeries
                            }
                        }
                    )
                    ChartLegendToggle(
                        label = "Output Tokens",
                        color = PulseIndigo,
                        enabled = showOutputSeries,
                        onClick = {
                            if (showInputSeries || !showOutputSeries) {
                                showOutputSeries = !showOutputSeries
                            }
                        }
                    )
                }
                if (chartStyle == TrendChartStyle.COMPOSED) {
                    ChartLegendToggle(
                        label = "Trend Line",
                        color = PulseEmerald,
                        enabled = showTrendOverlay,
                        onClick = { showTrendOverlay = !showTrendOverlay }
                    )
                }
                Text(
                    text = "แตะหรือลากบนกราฟเพื่อดูรายละเอียดรายวัน",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ChartLegendToggle(
    label: String,
    color: Color,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(if (enabled) color else color.copy(alpha = 0.25f))
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Compact Monthly Quota Progress Bar showing explicit 80% Warning and 95% Critical threshold markers.
 */
@Composable
fun MonthlyQuotaMilestoneBar(
    monthlyQuotaPercent: Float,
    usedLabel: String,
    limitLabel: String,
    modifier: Modifier = Modifier,
    title: String = "โควตา Token เดือนนี้"
) {
    val clampedFraction = (monthlyQuotaPercent / 100f).coerceIn(0f, 1f)
    val barColor = when {
        monthlyQuotaPercent >= 95f -> Color(0xFFFB7185)
        monthlyQuotaPercent >= 80f -> PulseAmber
        else -> PulseCyan
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$title ($usedLabel / $limitLabel)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${monthlyQuotaPercent.roundToInt()}%",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = barColor
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val trackHeight = 8.dp.toPx()
                val trackTop = (size.height - trackHeight) / 2f

                // Track background
                drawRoundRect(
                    color = Color(0xFF1E293B),
                    topLeft = Offset(0f, trackTop),
                    size = Size(size.width, trackHeight),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )

                // Fill progress
                val fillWidth = (size.width * clampedFraction).coerceAtLeast(if (monthlyQuotaPercent > 0f) 4.dp.toPx() else 0f)
                if (fillWidth > 0f) {
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(0f, trackTop),
                        size = Size(fillWidth, trackHeight),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                }

                // 80% Warning threshold tick marker
                val x80 = size.width * 0.80f
                drawLine(
                    color = PulseAmber,
                    start = Offset(x80, 0f),
                    end = Offset(x80, size.height),
                    strokeWidth = 2.dp.toPx()
                )

                // 95% Critical threshold tick marker
                val x95 = size.width * 0.95f
                drawLine(
                    color = Color(0xFFFB7185),
                    start = Offset(x95, 0f),
                    end = Offset(x95, size.height),
                    strokeWidth = 2.dp.toPx()
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "0%",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "▲ เตือน 80%",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = PulseAmber
                )
                Text(
                    text = "▲ วิกฤต 95%",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = Color(0xFFFB7185)
                )
            }
        }
    }
}
