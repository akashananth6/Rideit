package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ChartMetric
import com.example.data.ChartPoint
import com.example.data.DisciplineShare
import com.example.data.RideType
import com.example.data.UnitFormat
import com.example.data.WeeklyVolumeBucket
import com.example.ui.theme.MonoSeries1Dark
import com.example.ui.theme.MonoSeries1Light
import com.example.ui.theme.MonoSeries2Dark
import com.example.ui.theme.MonoSeries2Light
import com.example.ui.theme.MonoSeries3Dark
import com.example.ui.theme.MonoSeries3Light
import com.example.ui.theme.MonoSeries4Dark
import com.example.ui.theme.MonoSeries4Light
import com.example.ui.theme.MonoSeries5Dark
import com.example.ui.theme.MonoSeries5Light
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

private val DashPattern = PathEffect.dashPathEffect(floatArrayOf(6f, 8f))
private val BarDashPattern = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))

@Composable
fun rideTypeColor(type: RideType): Color {
    val dark = isSystemInDarkTheme()
    return when (type) {
        RideType.ROAD -> if (dark) MonoSeries1Dark else MonoSeries1Light
        RideType.GRAVEL -> if (dark) MonoSeries2Dark else MonoSeries2Light
        RideType.MTB -> if (dark) MonoSeries3Dark else MonoSeries3Light
        RideType.INDOOR -> if (dark) MonoSeries4Dark else MonoSeries4Light
        RideType.COMMUTE -> if (dark) MonoSeries5Dark else MonoSeries5Light
    }
}

@Composable
fun metricColor(metric: ChartMetric): Color = MaterialTheme.colorScheme.primary

@Composable
fun ProgressArcGauge(
    progress: Float,
    valueText: String,
    unitText: String,
    subtitleText: String,
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "arc_progress"
    )
    val trackColor = MaterialTheme.colorScheme.outlineVariant

    Box(
        modifier = modifier
            .size(136.dp)
            .drawWithCache {
                val strokeWidth = 10.dp.toPx()
                val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                val inset = strokeWidth / 2f + 4.dp.toPx()
                val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                val topLeft = Offset(inset, inset)
                onDrawBehind {
                    drawArc(
                        color = trackColor,
                        startAngle = 140f,
                        sweepAngle = 260f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = stroke
                    )
                    if (animatedProgress > 0f) {
                        drawArc(
                            color = accentColor,
                            startAngle = 140f,
                            sweepAngle = 260f * animatedProgress,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = stroke
                        )
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = valueText,
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = unitText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitleText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
fun TelemetryLineChart(
    points: List<ChartPoint>,
    metric: ChartMetric,
    useMetricUnits: Boolean,
    selectedIndex: Int?,
    onSelectIndex: (Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = MaterialTheme.colorScheme.primary
    val bgDot = MaterialTheme.colorScheme.surface
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val activeIdx = selectedIndex?.takeIf { it in points.indices } ?: points.lastIndex.takeIf { it >= 0 }

    val (minVal, span) = remember(points) {
        if (points.isEmpty()) 0.0 to 1.0
        else {
            val maxV = max(points.maxOf { it.value }, 1.0)
            val minV = (points.minOf { it.value } * 0.85).coerceAtLeast(0.0)
            val sp = (maxV - minV).takeIf { it > 0.001 } ?: maxV
            minV to sp
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        if (points.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (metric == ChartMetric.POWER) "Log rides with power watts to see this trend"
                    else "No ride data in this time range",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return@Column
        }

        val activePoint = activeIdx?.let { points[it] }
        if (activePoint != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activePoint.detailTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = UnitFormat.fullDate(activePoint.epochMs),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = UnitFormat.formatMetricValue(activePoint.value, metric, useMetricUnits),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .pointerInput(points) {
                    detectTapGestures { tap ->
                        if (points.size == 1) {
                            onSelectIndex(0)
                        } else {
                            val padX = 16.dp.toPx()
                            val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
                            val closest = points.indices.minByOrNull { idx ->
                                val x = padX + usableW * idx / (points.size - 1)
                                abs(x - tap.x)
                            }
                            onSelectIndex(closest)
                        }
                    }
                }
                .drawWithCache {
                    val padX = 16.dp.toPx()
                    val padTop = 14.dp.toPx()
                    val padBottom = 18.dp.toPx()
                    val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
                    val usableH = (size.height - padTop - padBottom).coerceAtLeast(1f)
                    val strokeStyle = Stroke(
                        width = 2.5.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                    val gridStrokeW = 1.dp.toPx()

                    val coords = points.mapIndexed { idx, pt ->
                        val x = if (points.size == 1) size.width / 2f else padX + usableW * idx / (points.size - 1)
                        val normalized = ((pt.value - minVal) / span).toFloat().coerceIn(0f, 1f)
                        Offset(x, padTop + usableH * (1f - normalized))
                    }

                    val linePath = Path()
                    val fillPath = Path()
                    val fillBrush = Brush.verticalGradient(
                        colors = listOf(accent.copy(alpha = 0.14f), Color.Transparent),
                        startY = padTop,
                        endY = padTop + usableH
                    )
                    if (coords.size >= 2) {
                        linePath.moveTo(coords.first().x, coords.first().y)
                        for (i in 1 until coords.size) {
                            linePath.lineTo(coords[i].x, coords[i].y)
                        }
                        fillPath.addPath(linePath)
                        fillPath.lineTo(coords.last().x, padTop + usableH)
                        fillPath.lineTo(coords.first().x, padTop + usableH)
                        fillPath.close()
                    }

                    val outerR = 9.dp.toPx()
                    val activeR = 4.5.dp.toPx()
                    val innerR = 2.dp.toPx()
                    val normalR = 2.8.dp.toPx()

                    onDrawBehind {
                        repeat(3) { i ->
                            val y = padTop + usableH * i / 2f
                            drawLine(
                                color = gridColor,
                                start = Offset(padX, y),
                                end = Offset(size.width - padX, y),
                                strokeWidth = gridStrokeW,
                                pathEffect = DashPattern
                            )
                        }

                        if (coords.size >= 2) {
                            drawPath(path = fillPath, brush = fillBrush)
                            drawPath(path = linePath, color = accent, style = strokeStyle)
                        }

                        if (activeIdx != null && activeIdx in coords.indices) {
                            val pt = coords[activeIdx]
                            drawLine(
                                color = accent.copy(alpha = 0.35f),
                                start = Offset(pt.x, padTop),
                                end = Offset(pt.x, padTop + usableH),
                                strokeWidth = gridStrokeW,
                                pathEffect = DashPattern
                            )
                        }

                        coords.forEachIndexed { idx, pt ->
                            if (idx == activeIdx) {
                                drawCircle(color = accent.copy(alpha = 0.2f), radius = outerR, center = pt)
                                drawCircle(color = accent, radius = activeR, center = pt)
                                drawCircle(color = bgDot, radius = innerR, center = pt)
                            } else {
                                drawCircle(color = accent, radius = normalR, center = pt)
                            }
                        }
                    }
                }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = points.first().label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (points.size > 2) {
                Text(
                    text = "Tap any point to inspect",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = points.last().label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun WeeklyVolumeBarChart(
    buckets: List<WeeklyVolumeBucket>,
    weeklyGoalKm: Double,
    useMetricUnits: Boolean,
    modifier: Modifier = Modifier,
) {
    val maxDist = remember(buckets, weeklyGoalKm) {
        max(buckets.maxOfOrNull { it.distanceKm } ?: 0.0, weeklyGoalKm * 1.1).coerceAtLeast(10.0)
    }
    val accent = MaterialTheme.colorScheme.primary
    val goalColor = MaterialTheme.colorScheme.onSurfaceVariant
    val emptyBarColor = MaterialTheme.colorScheme.surfaceVariant

    Column(modifier = modifier.fillMaxWidth()) {
        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .height(144.dp)
                .drawWithCache {
                    val gap = 10.dp.toPx()
                    val corner = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    val strokeW = 1.dp.toPx()
                    val barCount = buckets.size
                    val barWidth = if (barCount > 0) {
                        ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(8.dp.toPx())
                    } else 0f
                    val chartH = size.height - 6.dp.toPx()
                    val goalRatio = (weeklyGoalKm / maxDist).toFloat().coerceIn(0f, 1f)
                    val goalY = chartH * (1f - goalRatio)
                    val minBarH = 6.dp.toPx()

                    onDrawBehind {
                        if (barCount == 0) return@onDrawBehind
                        drawLine(
                            color = goalColor,
                            start = Offset(0f, goalY),
                            end = Offset(size.width, goalY),
                            strokeWidth = strokeW,
                            pathEffect = BarDashPattern
                        )
                        buckets.forEachIndexed { idx, bucket ->
                            val x = idx * (barWidth + gap)
                            drawRoundRect(
                                color = emptyBarColor,
                                topLeft = Offset(x, 0f),
                                size = Size(barWidth, chartH),
                                cornerRadius = corner
                            )
                            val ratio = (bucket.distanceKm / maxDist).toFloat().coerceIn(0f, 1f)
                            if (ratio > 0f) {
                                val h = (chartH * ratio).coerceAtLeast(minBarH)
                                val color = when {
                                    idx == buckets.lastIndex -> accent
                                    bucket.distanceKm >= weeklyGoalKm -> accent.copy(alpha = 0.8f)
                                    else -> accent.copy(alpha = 0.42f)
                                }
                                drawRoundRect(
                                    color = color,
                                    topLeft = Offset(x, chartH - h),
                                    size = Size(barWidth, h),
                                    cornerRadius = corner
                                )
                            }
                        }
                    }
                }
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            buckets.forEach { bucket ->
                Text(
                    text = bucket.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (bucket.label == "Now") FontWeight.Bold else FontWeight.Normal
                    ),
                    color = if (bucket.label == "Now") MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Weekly goal line: ${UnitFormat.formatDistance(weeklyGoalKm, useMetricUnits)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun DisciplineDonutChart(
    shares: List<DisciplineShare>,
    useMetricUnits: Boolean,
    modifier: Modifier = Modifier,
) {
    val sliceColors = shares.map { rideTypeColor(it.type) }
    val totalRides = remember(shares) { shares.sumOf { it.rideCount } }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier.size(112.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 14.dp.toPx()
                val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                val inset = strokeWidth / 2f + 2.dp.toPx()
                val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                val topLeft = Offset(inset, inset)
                var startAngle = -90f
                val gapDegrees = if (shares.size > 1) 3f else 0f

                shares.forEachIndexed { idx, share ->
                    val sweep = (share.fraction * 360f - gapDegrees).coerceAtLeast(3f)
                    drawArc(
                        color = sliceColors[idx],
                        startAngle = startAngle,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = stroke
                    )
                    startAngle += share.fraction * 360f
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "$totalRides",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "rides",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            shares.forEachIndexed { idx, share ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Canvas(modifier = Modifier.size(10.dp)) {
                            drawCircle(color = sliceColors[idx])
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = share.type.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "${(share.fraction * 100f).roundToInt()}% · ${UnitFormat.formatDistance(share.distanceKm, useMetricUnits)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
