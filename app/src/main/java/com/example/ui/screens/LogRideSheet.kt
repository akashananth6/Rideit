package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CycleRide
import com.example.data.RideInput
import com.example.data.RideMetricsCalculator
import com.example.data.RideType
import com.example.data.RiderGoals
import com.example.data.SurfaceType
import com.example.data.UnitFormat
import com.example.data.WeatherCondition
import com.example.ui.components.effortColor
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LogRideBottomSheet(
    existingRide: CycleRide?,
    goals: RiderGoals,
    recentBikes: List<String>,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (rideIdToEdit: String?, input: RideInput) -> Unit,
) {
    val metric = goals.useMetricUnits
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by remember { mutableStateOf(existingRide?.title.orEmpty()) }
    var rideType by remember { mutableStateOf(existingRide?.rideTypeEnum ?: RideType.ROAD) }
    var rideDateMs by remember { mutableLongStateOf(existingRide?.rideDateEpochMs ?: System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }

    var distanceText by remember {
        mutableStateOf(
            existingRide?.let {
                String.format(Locale.US, "%.1f", UnitFormat.distanceValue(it.distanceKm, metric))
            }.orEmpty()
        )
    }
    var hoursText by remember {
        mutableStateOf(existingRide?.let { (it.durationMinutes.toInt() / 60).takeIf { h -> h > 0 }?.toString() }.orEmpty())
    }
    var minutesText by remember {
        mutableStateOf(existingRide?.let { (it.durationMinutes.roundToInt() % 60).toString() }.orEmpty())
    }
    var manualAvgSpeedText by remember {
        mutableStateOf(
            existingRide?.let {
                val spd = if (metric) it.avgSpeedKmh else UnitFormat.kmToMiles(it.avgSpeedKmh)
                String.format(Locale.US, "%.1f", spd)
            }.orEmpty()
        )
    }
    var maxSpeedText by remember {
        mutableStateOf(
            existingRide?.maxSpeedKmh?.let {
                val spd = if (metric) it else UnitFormat.kmToMiles(it)
                String.format(Locale.US, "%.1f", spd)
            }.orEmpty()
        )
    }
    var elevationText by remember {
        mutableStateOf(
            existingRide?.let {
                val e = if (metric) it.elevationGainM.toDouble() else UnitFormat.metersToFeet(it.elevationGainM.toDouble())
                e.roundToInt().toString()
            }.orEmpty()
        )
    }
    var caloriesText by remember {
        mutableStateOf(existingRide?.caloriesBurned?.toString().orEmpty())
    }
    var avgHrText by remember { mutableStateOf(existingRide?.avgHeartRateBpm?.toString().orEmpty()) }
    var maxHrText by remember { mutableStateOf(existingRide?.maxHeartRateBpm?.toString().orEmpty()) }
    var cadenceText by remember { mutableStateOf(existingRide?.avgCadenceRpm?.toString().orEmpty()) }
    var powerText by remember { mutableStateOf(existingRide?.avgPowerWatts?.toString().orEmpty()) }

    var effortRating by remember { mutableIntStateOf(existingRide?.effortRating?.toInt() ?: 6) }
    var weather by remember { mutableStateOf(existingRide?.weatherEnum ?: WeatherCondition.SUNNY) }
    var surface by remember { mutableStateOf(existingRide?.surfaceEnum ?: SurfaceType.PAVED) }
    var bikeName by remember {
        mutableStateOf(existingRide?.bikeName ?: goals.defaultBikeName.orEmpty())
    }
    var routeNotes by remember { mutableStateOf(existingRide?.routeNotes.orEmpty()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val parsedDistKm = distanceText.toDoubleOrNull()?.let {
        if (metric) it else UnitFormat.milesToKm(it)
    } ?: 0.0
    val parsedDurationMin = (hoursText.toIntOrNull() ?: 0) * 60.0 + (minutesText.toDoubleOrNull() ?: 0.0)
    val autoAvgSpeedKmh = remember(parsedDistKm, parsedDurationMin) {
        RideMetricsCalculator.calculateAvgSpeedKmh(parsedDistKm, parsedDurationMin)
    }

    val bikeSuggestions = remember(recentBikes, goals.defaultBikeName) {
        (listOfNotNull(goals.defaultBikeName?.takeIf { it.isNotBlank() }) + recentBikes)
            .distinct()
            .take(5)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Sheet Title Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (existingRide == null) "New activity" else "Update activity",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (existingRide == null) stringResource(R.string.log_ride) else stringResource(R.string.edit_ride),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close))
                }
            }

            // Title & Date
            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 80) title = it },
                label = { Text("Ride Title *") },
                placeholder = { Text("e.g., Sunrise Harbor Loop") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ride_title_input")
            )

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { showDatePicker = true }
                    .testTag("ride_date_picker_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "RIDE DATE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = UnitFormat.fullDate(rideDateMs),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Icon(Icons.Outlined.CalendarToday, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
                }
            }

            // Ride Type chips
            SectionHeader("RIDE TYPE")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                RideType.entries.forEach { type ->
                    FilterChip(
                        selected = rideType == type,
                        onClick = {
                            rideType = type
                            if (type == RideType.INDOOR) {
                                weather = WeatherCondition.INDOOR
                                surface = SurfaceType.TRAINER
                            }
                        },
                        label = { Text(type.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("type_chip_${type.name.lowercase()}")
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Core Metrics
            SectionHeader("CORE TELEMETRY")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = distanceText,
                    onValueChange = { distanceText = it },
                    label = { Text("Distance (${UnitFormat.distanceUnit(metric)}) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1.2f)
                        .testTag("ride_distance_input")
                )
                OutlinedTextField(
                    value = hoursText,
                    onValueChange = { hoursText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Hours") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .weight(0.8f)
                        .testTag("ride_hours_input")
                )
                OutlinedTextField(
                    value = minutesText,
                    onValueChange = { minutesText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Mins *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .weight(0.8f)
                        .testTag("ride_minutes_input")
                )
            }

            // Live Calculated Speed Banner
            if (autoAvgSpeedKmh > 0.0) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Auto-calculated avg pace",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = UnitFormat.formatSpeed(autoAvgSpeedKmh, metric),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = manualAvgSpeedText,
                    onValueChange = { manualAvgSpeedText = it },
                    label = { Text("Avg Speed (${UnitFormat.speedUnit(metric)})") },
                    placeholder = { Text(if (autoAvgSpeedKmh > 0) UnitFormat.formatSpeed(autoAvgSpeedKmh, metric, false) else "Auto") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = maxSpeedText,
                    onValueChange = { maxSpeedText = it },
                    label = { Text("Max Speed (${UnitFormat.speedUnit(metric)})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                OutlinedTextField(
                    value = elevationText,
                    onValueChange = { elevationText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Elevation (${UnitFormat.elevationUnit(metric)})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ride_elevation_input")
                )
                OutlinedTextField(
                    value = caloriesText,
                    onValueChange = { caloriesText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Calories (kcal)") },
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                val elevRaw = elevationText.toLongOrNull() ?: 0L
                                val elevM = if (metric) elevRaw else UnitFormat.feetToMeters(elevRaw.toDouble()).roundToInt().toLong()
                                val est = RideMetricsCalculator.estimateCalories(
                                    distanceKm = parsedDistKm,
                                    durationMinutes = parsedDurationMin,
                                    elevationGainM = elevM,
                                    weightKg = goals.riderWeightKg ?: 72.0,
                                    effortRating = effortRating
                                )
                                if (est > 0L) caloriesText = est.toString()
                            }
                        ) {
                            Icon(
                                Icons.Outlined.AutoAwesome,
                                contentDescription = "Estimate calories",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ride_calories_input")
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Biometrics & Power
            SectionHeader("BIOMETRICS & POWER (OPTIONAL)")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = avgHrText,
                    onValueChange = { avgHrText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Avg HR (bpm)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = maxHrText,
                    onValueChange = { maxHrText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Max HR (bpm)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = cadenceText,
                    onValueChange = { cadenceText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Avg Cadence (rpm)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = powerText,
                    onValueChange = { powerText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Avg Power (W)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Perceived Effort Slider
            val rpeColor = effortColor(effortRating)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader("PERCEIVED EFFORT (RPE)")
                Text(
                    text = "$effortRating / 10 · ${UnitFormat.effortZoneLabel(effortRating)}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = rpeColor
                )
            }
            Slider(
                value = effortRating.toFloat(),
                onValueChange = { effortRating = it.roundToInt().coerceIn(1, 10) },
                valueRange = 1f..10f,
                steps = 8,
                colors = SliderDefaults.colors(
                    thumbColor = rpeColor,
                    activeTrackColor = rpeColor
                ),
                modifier = Modifier.testTag("ride_effort_slider")
            )

            // Weather chips
            SectionHeader("WEATHER")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                WeatherCondition.entries.forEach { w ->
                    FilterChip(
                        selected = weather == w,
                        onClick = { weather = w },
                        label = { Text(w.label) }
                    )
                }
            }

            // Surface chips
            SectionHeader("SURFACE")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SurfaceType.entries.forEach { s ->
                    FilterChip(
                        selected = surface == s,
                        onClick = { surface = s },
                        label = { Text(s.label) }
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Bike & Notes
            SectionHeader("EQUIPMENT & NOTES")
            OutlinedTextField(
                value = bikeName,
                onValueChange = { if (it.length <= 60) bikeName = it },
                label = { Text("Bike Used") },
                placeholder = { Text("e.g., Canyon Endurance CF") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ride_bike_input")
            )
            if (bikeSuggestions.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    bikeSuggestions.forEach { suggestion ->
                        FilterChip(
                            selected = bikeName == suggestion,
                            onClick = { bikeName = suggestion },
                            label = { Text(suggestion) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = routeNotes,
                onValueChange = { if (it.length <= 1000) routeNotes = it },
                label = { Text("Route Notes / Reflections") },
                placeholder = { Text("Wind, climbs, gearing, how your legs felt...") },
                minLines = 3,
                maxLines = 5,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ride_notes_input")
            )

            if (errorMessage != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Button(
                onClick = {
                    val cleanTitle = title.trim()
                    if (cleanTitle.isEmpty()) {
                        errorMessage = "Please give your ride a title."
                        return@Button
                    }
                    if (parsedDistKm <= 0.0 || parsedDistKm > 1500.0) {
                        errorMessage = "Enter a valid ride distance."
                        return@Button
                    }
                    if (parsedDurationMin <= 0.0 || parsedDurationMin > 2880.0) {
                        errorMessage = "Enter a valid ride duration."
                        return@Button
                    }

                    val avgSpeedOverride = manualAvgSpeedText.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()?.let {
                        if (metric) it else UnitFormat.milesToKm(it)
                    }
                    val finalAvgSpeed = (avgSpeedOverride ?: autoAvgSpeedKmh).coerceIn(0.0, 120.0)
                    val maxSpeedKmh = maxSpeedText.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()?.let {
                        (if (metric) it else UnitFormat.milesToKm(it)).coerceIn(0.0, 160.0)
                    }

                    val elevRaw = elevationText.toLongOrNull() ?: 0L
                    val elevM = (if (metric) elevRaw else UnitFormat.feetToMeters(elevRaw.toDouble()).roundToInt().toLong())
                        .coerceIn(0L, 30000L)

                    val calories = caloriesText.trim().takeIf { it.isNotEmpty() }?.toLongOrNull()?.coerceIn(0L, 25000L)
                        ?: RideMetricsCalculator.estimateCalories(
                            distanceKm = parsedDistKm,
                            durationMinutes = parsedDurationMin,
                            elevationGainM = elevM,
                            weightKg = goals.riderWeightKg ?: 72.0,
                            effortRating = effortRating
                        )

                    val input = RideInput(
                        title = cleanTitle,
                        rideType = rideType,
                        rideDateEpochMs = rideDateMs,
                        distanceKm = parsedDistKm,
                        durationMinutes = parsedDurationMin,
                        avgSpeedKmh = finalAvgSpeed,
                        maxSpeedKmh = maxSpeedKmh,
                        elevationGainM = elevM,
                        caloriesBurned = calories,
                        avgHeartRateBpm = avgHrText.toLongOrNull()?.takeIf { it in 1L..250L },
                        maxHeartRateBpm = maxHrText.toLongOrNull()?.takeIf { it in 1L..260L },
                        avgCadenceRpm = cadenceText.toLongOrNull()?.takeIf { it in 1L..200L },
                        avgPowerWatts = powerText.toLongOrNull()?.takeIf { it in 1L..2500L },
                        effortRating = effortRating.toLong(),
                        weather = weather,
                        surface = surface,
                        bikeName = bikeName.trim().takeIf { it.isNotEmpty() },
                        routeNotes = routeNotes.trim().takeIf { it.isNotEmpty() },
                    )
                    errorMessage = null
                    onSave(existingRide?.id?.takeIf { it.isNotBlank() }, input)
                },
                enabled = !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_ride_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.5.dp
                    )
                } else {
                    Text(
                        text = if (existingRide == null) stringResource(R.string.save_ride) else "Update Ride",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = rideDateMs)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { rideDateMs = it }
                    showDatePicker = false
                }) {
                    Text("Set Date")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
