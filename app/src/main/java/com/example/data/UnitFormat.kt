package com.example.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

object UnitFormat {
    private const val KM_TO_MI = 0.621371
    private const val M_TO_FT = 3.28084

    fun kmToMiles(km: Double): Double = km * KM_TO_MI
    fun milesToKm(mi: Double): Double = mi / KM_TO_MI
    fun metersToFeet(m: Double): Double = m * M_TO_FT
    fun feetToMeters(ft: Double): Double = ft / M_TO_FT

    fun distanceValue(km: Double, metric: Boolean): Double =
        if (metric) km else kmToMiles(km)

    fun distanceUnit(metric: Boolean): String = if (metric) "km" else "mi"
    fun speedUnit(metric: Boolean): String = if (metric) "km/h" else "mph"
    fun elevationUnit(metric: Boolean): String = if (metric) "m" else "ft"

    fun formatDistance(km: Double, metric: Boolean, includeUnit: Boolean = true): String {
        val value = distanceValue(km, metric)
        val formatted = if (value >= 100) String.format(Locale.US, "%.0f", value)
        else String.format(Locale.US, "%.1f", value)
        return if (includeUnit) "$formatted ${distanceUnit(metric)}" else formatted
    }

    fun formatSpeed(kmh: Double, metric: Boolean, includeUnit: Boolean = true): String {
        val value = if (metric) kmh else kmToMiles(kmh)
        val formatted = String.format(Locale.US, "%.1f", value)
        return if (includeUnit) "$formatted ${speedUnit(metric)}" else formatted
    }

    fun formatElevation(meters: Long, metric: Boolean, includeUnit: Boolean = true): String {
        val value = if (metric) meters.toDouble() else metersToFeet(meters.toDouble())
        val formatted = String.format(Locale.US, "%,d", value.roundToInt())
        return if (includeUnit) "$formatted ${elevationUnit(metric)}" else formatted
    }

    fun formatDuration(minutes: Double): String {
        val totalMin = minutes.roundToInt().coerceAtLeast(0)
        val h = totalMin / 60
        val m = totalMin % 60
        return when {
            h == 0 -> "${m}m"
            m == 0 -> "${h}h"
            else -> "${h}h ${m}m"
        }
    }

    fun formatMetricValue(value: Double, metric: ChartMetric, useMetricUnits: Boolean): String {
        return when (metric) {
            ChartMetric.DISTANCE -> "${String.format(Locale.US, "%.1f", value)} ${distanceUnit(useMetricUnits)}"
            ChartMetric.SPEED -> "${String.format(Locale.US, "%.1f", value)} ${speedUnit(useMetricUnits)}"
            ChartMetric.ELEVATION -> "${String.format(Locale.US, "%,d", value.roundToInt())} ${elevationUnit(useMetricUnits)}"
            ChartMetric.POWER -> "${value.roundToInt()} W"
            ChartMetric.CALORIES -> "${String.format(Locale.US, "%,d", value.roundToInt())} kcal"
        }
    }

    fun shortDate(epochMs: Long): String {
        if (epochMs <= 0L) return ""
        return SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(epochMs))
    }

    fun fullDate(epochMs: Long): String {
        if (epochMs <= 0L) return ""
        return SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault()).format(Date(epochMs))
    }

    fun effortZoneLabel(effort: Int): String = when (effort) {
        in 1..2 -> "Recovery"
        in 3..4 -> "Endurance"
        in 5..6 -> "Tempo"
        in 7..8 -> "Threshold"
        9 -> "VO2 Max"
        else -> "All-Out"
    }
}
