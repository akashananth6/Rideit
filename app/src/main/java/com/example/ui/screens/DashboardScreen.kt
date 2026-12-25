package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Terrain
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ChartMetric
import com.example.data.CycleRide
import com.example.data.DashboardSummary
import com.example.data.RideMetricsCalculator
import com.example.data.RiderGoals
import com.example.data.TimeRange
import com.example.data.UnitFormat
import com.example.ui.components.EmptyRidesState
import com.example.ui.components.ProgressArcGauge
import com.example.ui.components.RideSummaryCard
import com.example.ui.components.TelemetryKpiCard
import com.example.ui.components.TelemetryLineChart
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun DashboardScreen(
    riderName: String,
    rides: List<CycleRide>,
    goals: RiderGoals,
    summary: DashboardSummary,
    selectedRange: TimeRange,
    selectedMetric: ChartMetric,
    onSelectRange: (TimeRange) -> Unit,
    onSelectMetric: (ChartMetric) -> Unit,
    onToggleUnits: () -> Unit,
    onOpenGoals: () -> Unit,
    onLogRide: () -> Unit,
    onViewAllRides: () -> Unit,
    onRideClick: (CycleRide) -> Unit,
    modifier: Modifier = Modifier,
) {
    val metric = goals.useMetricUnits
    var selectedChartIdx by remember(selectedRange, selectedMetric, rides.size) { mutableStateOf<Int?>(null) }

    val chartPoints = remember(rides, selectedRange, selectedMetric, metric) {
        RideMetricsCalculator.buildChartSeries(rides, selectedRange, selectedMetric, metric)
    }
    val recentRides = remember(rides) { rides.take(4) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = 104.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Stock Android Top Header with Rideit Logo
        item(contentType = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_rideit_logo),
                        contentDescription = "Rideit logo",
                        colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onBackground),
                        modifier = Modifier.size(34.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Rideit",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Welcome back, ${riderName.substringBefore(" ").ifBlank { "Rider" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onToggleUnits)
                            .testTag("unit_toggle_button")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (metric) "KM" else "MI",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = onOpenGoals,
                        modifier = Modifier.testTag("open_goals_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = stringResource(R.string.cd_goals_button),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        if (rides.isEmpty()) {
            item {
                EmptyRidesState(onLogFirstRide = onLogRide)
            }
            item {
                WeeklyGoalCard(
                    summary = summary,
                    goals = goals,
                    useMetricUnits = metric,
                    onClick = onOpenGoals
                )
            }
            return@LazyColumn
        }

        item {
            WeeklyGoalCard(
                summary = summary,
                goals = goals,
                useMetricUnits = metric,
                onClick = onOpenGoals
            )
        }

        // Time Range Selector
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Overview",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TimeRange.entries.forEach { range ->
                        val active = range == selectedRange
                        Surface(
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(
                                1.dp,
                                if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onSelectRange(range) }
                                .testTag("range_${range.label}")
                        ) {
                            Text(
                                text = range.label,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                color = if (active) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }
        }

        // 2x2 KPI Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TelemetryKpiCard(
                        label = "Distance",
                        value = UnitFormat.formatDistance(summary.periodDistanceKm, metric, includeUnit = false),
                        unit = UnitFormat.distanceUnit(metric),
                        icon = Icons.Outlined.Route,
                        deltaPct = summary.distanceDeltaPct,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryKpiCard(
                        label = "Avg speed",
                        value = UnitFormat.formatSpeed(summary.periodAvgSpeedKmh, metric, includeUnit = false),
                        unit = UnitFormat.speedUnit(metric),
                        icon = Icons.Outlined.Speed,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TelemetryKpiCard(
                        label = "Elevation",
                        value = UnitFormat.formatElevation(summary.periodElevationM, metric, includeUnit = false),
                        unit = UnitFormat.elevationUnit(metric),
                        icon = Icons.Outlined.Terrain,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryKpiCard(
                        label = "Saddle time",
                        value = UnitFormat.formatDuration(summary.periodDurationMin),
                        unit = "${summary.periodRideCount} rides",
                        icon = Icons.Outlined.Schedule,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Progress Chart Card
        item {
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Progress trend",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${chartPoints.size} sessions",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ChartMetric.entries.forEach { m ->
                            val isSelected = m == selectedMetric
                            FilterChip(
                                selected = isSelected,
                                onClick = { onSelectMetric(m) },
                                label = { Text(m.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("metric_${m.name.lowercase()}")
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    TelemetryLineChart(
                        points = chartPoints,
                        metric = selectedMetric,
                        useMetricUnits = metric,
                        selectedIndex = selectedChartIdx,
                        onSelectIndex = { selectedChartIdx = it }
                    )
                }
            }
        }

        // Personal Bests Strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Personal bests",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PersonalBestChip(
                        title = "Longest",
                        value = UnitFormat.formatDistance(summary.personalBests.longestRideKm, metric),
                        subtitle = summary.personalBests.longestRideTitle,
                        icon = Icons.Outlined.EmojiEvents
                    )
                    PersonalBestChip(
                        title = "Fastest avg",
                        value = UnitFormat.formatSpeed(summary.personalBests.fastestAvgSpeedKmh, metric),
                        subtitle = summary.personalBests.fastestRideTitle,
                        icon = Icons.Outlined.Speed
                    )
                    PersonalBestChip(
                        title = "Biggest climb",
                        value = UnitFormat.formatElevation(summary.personalBests.biggestClimbM, metric),
                        subtitle = summary.personalBests.biggestClimbTitle,
                        icon = Icons.Outlined.Terrain
                    )
                    if (summary.personalBests.highestPowerWatts > 0L) {
                        PersonalBestChip(
                            title = "Best power",
                            value = "${summary.personalBests.highestPowerWatts} W",
                            subtitle = summary.personalBests.highestPowerTitle,
                            icon = Icons.Outlined.Bolt
                        )
                    }
                    PersonalBestChip(
                        title = "Total calories",
                        value = String.format(Locale.US, "%,d", summary.periodCalories),
                        subtitle = selectedRange.label,
                        icon = Icons.Outlined.LocalFireDepartment
                    )
                }
            }
        }

        // Recent Rides Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recent rides",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                TextButton(
                    onClick = onViewAllRides,
                    modifier = Modifier.testTag("view_all_rides_button")
                ) {
                    Text("View all (${rides.size})")
                }
            }
        }

        items(
            items = recentRides,
            key = { it.id },
            contentType = { "ride_card" }
        ) { ride ->
            RideSummaryCard(
                ride = ride,
                useMetricUnits = metric,
                onClick = { onRideClick(ride) }
            )
        }
    }
}

@Composable
private fun WeeklyGoalCard(
    summary: DashboardSummary,
    goals: RiderGoals,
    useMetricUnits: Boolean,
    onClick: () -> Unit,
) {
    val weekDistProgress = (summary.weeklyDistanceKm / goals.weeklyDistanceGoalKm.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f)
    val weekElevProgress = if (goals.weeklyElevationGoalM > 0L) {
        (summary.weeklyElevationM.toFloat() / goals.weeklyElevationGoalM.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val monthProgress = (summary.monthlyDistanceKm / goals.monthlyDistanceGoalKm.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f)
    val pct = (weekDistProgress * 100f).roundToInt()

    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .testTag("weekly_goal_card"),
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ProgressArcGauge(
                progress = weekDistProgress,
                valueText = UnitFormat.formatDistance(summary.weeklyDistanceKm, useMetricUnits, includeUnit = false),
                unitText = "${UnitFormat.distanceUnit(useMetricUnits)} this wk",
                subtitleText = "$pct% of ${UnitFormat.formatDistance(goals.weeklyDistanceGoalKm, useMetricUnits)}",
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.LocalFireDepartment,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${summary.streakWeeks} week streak",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                GoalMiniBar(
                    label = "Weekly rides",
                    valueText = "${summary.weeklyRideCount} / ${goals.weeklyRidesGoal}",
                    progress = (summary.weeklyRideCount.toFloat() / goals.weeklyRidesGoal.coerceAtLeast(1L)).coerceIn(0f, 1f)
                )
                GoalMiniBar(
                    label = "Weekly climb",
                    valueText = "${UnitFormat.formatElevation(summary.weeklyElevationM, useMetricUnits, false)} / ${UnitFormat.formatElevation(goals.weeklyElevationGoalM, useMetricUnits)}",
                    progress = weekElevProgress
                )
                GoalMiniBar(
                    label = "Monthly distance",
                    valueText = "${UnitFormat.formatDistance(summary.monthlyDistanceKm, useMetricUnits, false)} / ${UnitFormat.formatDistance(goals.monthlyDistanceGoalKm, useMetricUnits)}",
                    progress = monthProgress
                )
            }
        }
    }
}

@Composable
private fun GoalMiniBar(label: String, valueText: String, progress: Float) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { progress },
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.outlineVariant,
            strokeCap = StrokeCap.Round,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(4.dp))
        )
    }
}

@Composable
private fun PersonalBestChip(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
) {
    OutlinedCard(
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.width(148.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            if (subtitle.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
