package com.example.data

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Calendar
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.roundToInt

enum class RideType(val label: String) {
    ROAD("Road"),
    GRAVEL("Gravel"),
    MTB("MTB"),
    INDOOR("Indoor"),
    COMMUTE("Commute");

    companion object {
        fun fromRaw(raw: String?): RideType =
            entries.firstOrNull { it.name == raw } ?: ROAD
    }
}

enum class WeatherCondition(val label: String) {
    SUNNY("Sunny"),
    CLOUDY("Cloudy"),
    WINDY("Windy"),
    RAINY("Rainy"),
    COLD("Cold"),
    HOT("Hot"),
    INDOOR("Indoor");

    companion object {
        fun fromRaw(raw: String?): WeatherCondition =
            entries.firstOrNull { it.name == raw } ?: SUNNY
    }
}

enum class SurfaceType(val label: String) {
    PAVED("Paved"),
    GRAVEL("Gravel"),
    TRAIL("Trail"),
    MIXED("Mixed"),
    TRAINER("Trainer");

    companion object {
        fun fromRaw(raw: String?): SurfaceType =
            entries.firstOrNull { it.name == raw } ?: PAVED
    }
}

@Immutable
@Keep
@IgnoreExtraProperties
data class CycleRide(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val rideType: String = RideType.ROAD.name,
    val rideDateEpochMs: Long = 0L,
    val distanceKm: Double = 0.0,
    val durationMinutes: Double = 0.0,
    val avgSpeedKmh: Double = 0.0,
    val maxSpeedKmh: Double? = null,
    val elevationGainM: Long = 0L,
    val caloriesBurned: Long = 0L,
    val avgHeartRateBpm: Long? = null,
    val maxHeartRateBpm: Long? = null,
    val avgCadenceRpm: Long? = null,
    val avgPowerWatts: Long? = null,
    val effortRating: Long = 5L,
    val weather: String = WeatherCondition.SUNNY.name,
    val surface: String = SurfaceType.PAVED.name,
    val bikeName: String? = null,
    val routeNotes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val rideTypeEnum: RideType get() = RideType.fromRaw(rideType)
    val weatherEnum: WeatherCondition get() = WeatherCondition.fromRaw(weather)
    val surfaceEnum: SurfaceType get() = SurfaceType.fromRaw(surface)
}

@Immutable
@Keep
@IgnoreExtraProperties
data class RiderGoals(
    @DocumentId val id: String = "",
    val userId: String = "",
    val weeklyDistanceGoalKm: Double = 100.0,
    val monthlyDistanceGoalKm: Double = 400.0,
    val weeklyElevationGoalM: Long = 1000L,
    val weeklyRidesGoal: Long = 4L,
    val useMetricUnits: Boolean = true,
    val riderWeightKg: Double? = 72.0,
    val defaultBikeName: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

enum class TimeRange(val label: String, val days: Int?) {
    WEEK("7D", 7),
    MONTH("30D", 30),
    QUARTER("90D", 90),
    ALL("ALL", null)
}

enum class ChartMetric(val label: String) {
    DISTANCE("Dist"),
    SPEED("Speed"),
    ELEVATION("Elev"),
    POWER("Power"),
    CALORIES("Cal")
}

@Immutable
data class ChartPoint(
    val id: String,
    val label: String,
    val detailTitle: String,
    val value: Double,
    val epochMs: Long,
)

@Immutable
data class WeeklyVolumeBucket(
    val label: String,
    val distanceKm: Double,
    val elevationM: Long,
    val rideCount: Int,
)

@Immutable
data class DisciplineShare(
    val type: RideType,
    val distanceKm: Double,
    val rideCount: Int,
    val fraction: Float,
)

@Immutable
data class BikeOdometer(
    val bikeName: String,
    val totalDistanceKm: Double,
    val rideCount: Int,
)

@Immutable
data class PersonalBests(
    val longestRideKm: Double = 0.0,
    val longestRideTitle: String = "",
    val fastestAvgSpeedKmh: Double = 0.0,
    val fastestRideTitle: String = "",
    val biggestClimbM: Long = 0L,
    val biggestClimbTitle: String = "",
    val highestPowerWatts: Long = 0L,
    val highestPowerTitle: String = "",
    val peakSpeedKmh: Double = 0.0,
)

@Immutable
data class DashboardSummary(
    val weeklyDistanceKm: Double = 0.0,
    val weeklyElevationM: Long = 0L,
    val weeklyRideCount: Int = 0,
    val monthlyDistanceKm: Double = 0.0,
    val streakWeeks: Int = 0,
    val periodDistanceKm: Double = 0.0,
    val periodAvgSpeedKmh: Double = 0.0,
    val periodElevationM: Long = 0L,
    val periodDurationMin: Double = 0.0,
    val periodCalories: Long = 0L,
    val periodRideCount: Int = 0,
    val periodAvgHeartRate: Int? = null,
    val periodAvgCadence: Int? = null,
    val periodAvgPower: Int? = null,
    val periodAvgEffort: Double = 0.0,
    val distanceDeltaPct: Double? = null,
    val totalDistanceKm: Double = 0.0,
    val totalRides: Int = 0,
    val personalBests: PersonalBests = PersonalBests(),
    val weeklyBuckets: List<WeeklyVolumeBucket> = emptyList(),
    val disciplineShares: List<DisciplineShare> = emptyList(),
    val bikeOdometers: List<BikeOdometer> = emptyList(),
    val recentBikes: List<String> = emptyList(),
)

object RideMetricsCalculator {

    fun calculateAvgSpeedKmh(distanceKm: Double, durationMinutes: Double): Double {
        if (distanceKm <= 0.0 || durationMinutes <= 0.0) return 0.0
        val hours = durationMinutes / 60.0
        return (distanceKm / hours).coerceIn(0.0, 120.0)
    }

    /**
     * Estimates calories burned using cycling MET approximation adjusted by speed, weight,
     * and elevation climb cost.
     */
    fun estimateCalories(
        distanceKm: Double,
        durationMinutes: Double,
        elevationGainM: Long,
        weightKg: Double = 72.0,
        effortRating: Int = 5,
    ): Long {
        if (durationMinutes <= 0.0) return 0L
        val safeWeight = weightKg.coerceIn(30.0, 200.0)
        val avgSpeed = calculateAvgSpeedKmh(distanceKm, durationMinutes)
        val speedMet = when {
            avgSpeed < 16.0 -> 4.5
            avgSpeed < 19.3 -> 6.8
            avgSpeed < 22.5 -> 8.0
            avgSpeed < 25.7 -> 10.0
            avgSpeed < 30.5 -> 12.0
            else -> 14.5
        }
        val effortAdjust = 0.8 + (effortRating.coerceIn(1, 10) * 0.04)
        val baseCalories = speedMet * effortAdjust * safeWeight * (durationMinutes / 60.0)
        val climbBonus = elevationGainM.coerceAtLeast(0L) * 0.09 * (safeWeight / 70.0)
        return (baseCalories + climbBonus).roundToInt().coerceIn(0, 25000).toLong()
    }

    fun startOfCurrentWeekMs(nowMs: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = nowMs
        cal.firstDayOfWeek = Calendar.MONDAY
        cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        if (cal.timeInMillis > nowMs) {
            cal.add(Calendar.DAY_OF_YEAR, -7)
        }
        return cal.timeInMillis
    }

    fun startOfCurrentMonthMs(nowMs: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = nowMs
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun filterByRange(rides: List<CycleRide>, range: TimeRange, nowMs: Long = System.currentTimeMillis()): List<CycleRide> {
        val days = range.days ?: return rides
        val cutoff = nowMs - TimeUnit.DAYS.toMillis(days.toLong())
        return rides.filter { it.rideDateEpochMs >= cutoff }
    }

    fun computeSummary(
        rides: List<CycleRide>,
        range: TimeRange,
        nowMs: Long = System.currentTimeMillis(),
    ): DashboardSummary {
        if (rides.isEmpty()) return DashboardSummary()

        val weekStart = startOfCurrentWeekMs(nowMs)
        val monthStart = startOfCurrentMonthMs(nowMs)

        val weeklyRides = rides.filter { it.rideDateEpochMs >= weekStart }
        val monthlyRides = rides.filter { it.rideDateEpochMs >= monthStart }
        val periodRides = filterByRange(rides, range, nowMs)

        val periodDistance = periodRides.sumOf { it.distanceKm }
        val periodDuration = periodRides.sumOf { it.durationMinutes }
        val periodElevation = periodRides.sumOf { it.elevationGainM }
        val periodCalories = periodRides.sumOf { it.caloriesBurned }
        val periodWeightedSpeed = if (periodDuration > 0.0) {
            periodDistance / (periodDuration / 60.0)
        } else {
            periodRides.map { it.avgSpeedKmh }.filter { it > 0.0 }.average().takeIf { !it.isNaN() } ?: 0.0
        }

        val deltaPct: Double? = range.days?.let { days ->
            val currentStart = nowMs - TimeUnit.DAYS.toMillis(days.toLong())
            val prevStart = currentStart - TimeUnit.DAYS.toMillis(days.toLong())
            val prevDistance = rides.filter { it.rideDateEpochMs in prevStart until currentStart }.sumOf { it.distanceKm }
            if (prevDistance > 0.1) ((periodDistance - prevDistance) / prevDistance) * 100.0 else null
        }

        val hrList = periodRides.mapNotNull { it.avgHeartRateBpm?.takeIf { hr -> hr > 0 } }
        val cadList = periodRides.mapNotNull { it.avgCadenceRpm?.takeIf { c -> c > 0 } }
        val pwrList = periodRides.mapNotNull { it.avgPowerWatts?.takeIf { p -> p > 0 } }

        val longest = rides.maxByOrNull { it.distanceKm }
        val fastest = rides.filter { it.distanceKm >= 3.0 }.maxByOrNull { it.avgSpeedKmh } ?: rides.maxByOrNull { it.avgSpeedKmh }
        val biggestClimb = rides.maxByOrNull { it.elevationGainM }
        val highestPower = rides.filter { (it.avgPowerWatts ?: 0L) > 0L }.maxByOrNull { it.avgPowerWatts ?: 0L }
        val peakSpeed = rides.mapNotNull { it.maxSpeedKmh }.maxOrNull() ?: 0.0

        val totalDist = rides.sumOf { it.distanceKm }

        // 8-week volume buckets
        val buckets = (7 downTo 0).map { weeksAgo ->
            val start = weekStart - TimeUnit.DAYS.toMillis((weeksAgo * 7).toLong())
            val end = start + TimeUnit.DAYS.toMillis(7L)
            val weekItems = rides.filter { it.rideDateEpochMs in start until end }
            val label = if (weeksAgo == 0) "Now" else "-${weeksAgo}w"
            WeeklyVolumeBucket(
                label = label,
                distanceKm = weekItems.sumOf { it.distanceKm },
                elevationM = weekItems.sumOf { it.elevationGainM },
                rideCount = weekItems.size,
            )
        }

        // Streak in consecutive weeks with at least 1 ride
        var streak = 0
        for (weeksAgo in 0..52) {
            val start = weekStart - TimeUnit.DAYS.toMillis((weeksAgo * 7).toLong())
            val end = start + TimeUnit.DAYS.toMillis(7L)
            val hasRide = rides.any { it.rideDateEpochMs in start until end }
            if (hasRide) {
                streak++
            } else if (weeksAgo == 0) {
                // Allow current week to be in progress without breaking prior streak
                continue
            } else {
                break
            }
        }

        val disciplineShares = RideType.entries.mapNotNull { type ->
            val group = rides.filter { it.rideTypeEnum == type }
            if (group.isEmpty()) null else {
                val dist = group.sumOf { it.distanceKm }
                DisciplineShare(
                    type = type,
                    distanceKm = dist,
                    rideCount = group.size,
                    fraction = if (totalDist > 0.0) (dist / totalDist).toFloat() else (group.size.toFloat() / max(1, rides.size))
                )
            }
        }.sortedByDescending { it.distanceKm }

        val bikeOdometers = rides
            .mapNotNull { ride -> ride.bikeName?.trim()?.takeIf { it.isNotEmpty() }?.let { it to ride } }
            .groupBy({ it.first }, { it.second })
            .map { (name, group) ->
                BikeOdometer(
                    bikeName = name,
                    totalDistanceKm = group.sumOf { it.distanceKm },
                    rideCount = group.size
                )
            }
            .sortedByDescending { it.totalDistanceKm }

        val recentBikes = rides
            .sortedByDescending { it.rideDateEpochMs }
            .mapNotNull { it.bikeName?.trim()?.takeIf { name -> name.isNotEmpty() } }
            .distinct()
            .take(6)

        return DashboardSummary(
            weeklyDistanceKm = weeklyRides.sumOf { it.distanceKm },
            weeklyElevationM = weeklyRides.sumOf { it.elevationGainM },
            weeklyRideCount = weeklyRides.size,
            monthlyDistanceKm = monthlyRides.sumOf { it.distanceKm },
            streakWeeks = streak,
            periodDistanceKm = periodDistance,
            periodAvgSpeedKmh = periodWeightedSpeed,
            periodElevationM = periodElevation,
            periodDurationMin = periodDuration,
            periodCalories = periodCalories,
            periodRideCount = periodRides.size,
            periodAvgHeartRate = hrList.takeIf { it.isNotEmpty() }?.average()?.roundToInt(),
            periodAvgCadence = cadList.takeIf { it.isNotEmpty() }?.average()?.roundToInt(),
            periodAvgPower = pwrList.takeIf { it.isNotEmpty() }?.average()?.roundToInt(),
            periodAvgEffort = periodRides.map { it.effortRating }.average().takeIf { !it.isNaN() } ?: 0.0,
            distanceDeltaPct = deltaPct,
            totalDistanceKm = totalDist,
            totalRides = rides.size,
            personalBests = PersonalBests(
                longestRideKm = longest?.distanceKm ?: 0.0,
                longestRideTitle = longest?.title.orEmpty(),
                fastestAvgSpeedKmh = fastest?.avgSpeedKmh ?: 0.0,
                fastestRideTitle = fastest?.title.orEmpty(),
                biggestClimbM = biggestClimb?.elevationGainM ?: 0L,
                biggestClimbTitle = biggestClimb?.title.orEmpty(),
                highestPowerWatts = highestPower?.avgPowerWatts ?: 0L,
                highestPowerTitle = highestPower?.title.orEmpty(),
                peakSpeedKmh = peakSpeed,
            ),
            weeklyBuckets = buckets,
            disciplineShares = disciplineShares,
            bikeOdometers = bikeOdometers,
            recentBikes = recentBikes,
        )
    }

    fun buildChartSeries(
        rides: List<CycleRide>,
        range: TimeRange,
        metric: ChartMetric,
        useMetricUnits: Boolean,
    ): List<ChartPoint> {
        val sorted = filterByRange(rides, range).sortedBy { it.rideDateEpochMs }
        val relevant = if (metric == ChartMetric.POWER) {
            sorted.filter { (it.avgPowerWatts ?: 0L) > 0L }
        } else {
            sorted
        }
        return relevant.takeLast(20).map { ride ->
            val value = when (metric) {
                ChartMetric.DISTANCE -> if (useMetricUnits) ride.distanceKm else UnitFormat.kmToMiles(ride.distanceKm)
                ChartMetric.SPEED -> if (useMetricUnits) ride.avgSpeedKmh else UnitFormat.kmToMiles(ride.avgSpeedKmh)
                ChartMetric.ELEVATION -> if (useMetricUnits) ride.elevationGainM.toDouble() else UnitFormat.metersToFeet(ride.elevationGainM.toDouble())
                ChartMetric.POWER -> (ride.avgPowerWatts ?: 0L).toDouble()
                ChartMetric.CALORIES -> ride.caloriesBurned.toDouble()
            }
            ChartPoint(
                id = ride.id,
                label = UnitFormat.shortDate(ride.rideDateEpochMs),
                detailTitle = ride.title,
                value = value,
                epochMs = ride.rideDateEpochMs,
            )
        }
    }
}
