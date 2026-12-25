package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.DirectionsBike
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CycleRide
import com.example.data.DashboardSummary
import com.example.data.RiderGoals
import com.example.data.UnitFormat
import com.example.ui.components.DisciplineDonutChart
import com.example.ui.components.EmptyRidesState
import com.example.ui.components.WeeklyVolumeBarChart
import java.util.Locale

@Composable
fun ProgressScreen(
    rides: List<CycleRide>,
    goals: RiderGoals,
    summary: DashboardSummary,
    onLogRide: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val metric = goals.useMetricUnits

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
        item(key = "header", contentType = "header") {
            Column {
                Text(
                    text = "Progress",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Analytics and training trends",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (rides.isEmpty()) {
            item(key = "empty", contentType = "empty") { EmptyRidesState(onLogFirstRide = onLogRide) }
            return@LazyColumn
        }

        item(key = "lifetime_stats", contentType = "summary_card") {
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    LifetimeStat("All-time dist", UnitFormat.formatDistance(summary.totalDistanceKm, metric))
                    LifetimeStat("Total rides", "${summary.totalRides}")
                    LifetimeStat("Peak speed", UnitFormat.formatSpeed(summary.personalBests.peakSpeedKmh, metric))
                }
            }
        }

        item(key = "weekly_volume", contentType = "chart_card") {
            SectionCard(title = "8-week distance volume", subtitle = "Last 8 weeks") {
                WeeklyVolumeBarChart(
                    buckets = summary.weeklyBuckets,
                    weeklyGoalKm = goals.weeklyDistanceGoalKm,
                    useMetricUnits = metric
                )
            }
        }

        item(key = "biometrics", contentType = "stats_card") {
            SectionCard(title = "Biometrics & effort", subtitle = "Period averages") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BioStatTile(
                        label = "Avg HR",
                        value = summary.periodAvgHeartRate?.let { "$it bpm" } ?: "—",
                        icon = Icons.Outlined.FavoriteBorder,
                        modifier = Modifier.weight(1f)
                    )
                    BioStatTile(
                        label = "Avg cad",
                        value = summary.periodAvgCadence?.let { "$it rpm" } ?: "—",
                        icon = Icons.Outlined.Speed,
                        modifier = Modifier.weight(1f)
                    )
                    BioStatTile(
                        label = "Avg pwr",
                        value = summary.periodAvgPower?.let { "$it W" } ?: "—",
                        icon = Icons.Outlined.Bolt,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Average perceived effort (RPE)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${String.format(Locale.US, "%.1f", summary.periodAvgEffort)} / 10",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { (summary.periodAvgEffort / 10.0).toFloat().coerceIn(0f, 1f) },
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.outlineVariant,
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(MaterialTheme.shapes.small)
                )
            }
        }

        if (summary.disciplineShares.isNotEmpty()) {
            item(key = "disciplines", contentType = "chart_card") {
                SectionCard(title = "Ride disciplines", subtitle = "By distance") {
                    DisciplineDonutChart(
                        shares = summary.disciplineShares,
                        useMetricUnits = metric
                    )
                }
            }
        }

        item(key = "records", contentType = "list_card") {
            SectionCard(title = "All-time records", subtitle = "Logged bests") {
                RecordRow("Longest ride", UnitFormat.formatDistance(summary.personalBests.longestRideKm, metric), summary.personalBests.longestRideTitle)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                RecordRow("Fastest avg speed", UnitFormat.formatSpeed(summary.personalBests.fastestAvgSpeedKmh, metric), summary.personalBests.fastestRideTitle)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                RecordRow("Biggest single climb", UnitFormat.formatElevation(summary.personalBests.biggestClimbM, metric), summary.personalBests.biggestClimbTitle)
                if (summary.personalBests.highestPowerWatts > 0L) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    RecordRow("Highest avg power", "${summary.personalBests.highestPowerWatts} W", summary.personalBests.highestPowerTitle)
                }
                if (summary.personalBests.peakSpeedKmh > 0.0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    RecordRow("Top max speed", UnitFormat.formatSpeed(summary.personalBests.peakSpeedKmh, metric), "Peak recorded")
                }
            }
        }

        if (summary.bikeOdometers.isNotEmpty()) {
            item(key = "bike_odometers", contentType = "list_card") {
                SectionCard(title = "Bike odometers", subtitle = "${summary.bikeOdometers.size} bikes") {
                    summary.bikeOdometers.forEachIndexed { idx, bike ->
                        if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Outlined.DirectionsBike,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = bike.bikeName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${bike.rideCount} rides",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(
                                text = UnitFormat.formatDistance(bike.totalDistanceKm, metric),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit,
) {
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
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
private fun LifetimeStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun BioStatTile(
    label: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.small
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RecordRow(label: String, value: String, rideTitle: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (rideTitle.isNotBlank()) {
                Text(
                    text = rideTitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
