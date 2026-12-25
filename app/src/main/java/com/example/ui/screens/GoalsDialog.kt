package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.RiderGoals
import com.example.data.UnitFormat
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoalsBottomSheet(
    currentGoals: RiderGoals,
    userDisplayName: String?,
    userEmail: String?,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (RiderGoals) -> Unit,
    onSignOut: () -> Unit,
    isGuest: Boolean = false,
    onSignIn: () -> Unit = {},
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var useMetric by remember { mutableStateOf(currentGoals.useMetricUnits) }
    var weeklyDistText by remember {
        mutableStateOf(
            String.format(
                Locale.US,
                "%.0f",
                UnitFormat.distanceValue(currentGoals.weeklyDistanceGoalKm, currentGoals.useMetricUnits)
            )
        )
    }
    var monthlyDistText by remember {
        mutableStateOf(
            String.format(
                Locale.US,
                "%.0f",
                UnitFormat.distanceValue(currentGoals.monthlyDistanceGoalKm, currentGoals.useMetricUnits)
            )
        )
    }
    var weeklyElevText by remember {
        val elevVal = if (currentGoals.useMetricUnits) currentGoals.weeklyElevationGoalM.toDouble()
        else UnitFormat.metersToFeet(currentGoals.weeklyElevationGoalM.toDouble())
        mutableStateOf(elevVal.roundToInt().toString())
    }
    var weeklyRidesText by remember { mutableStateOf(currentGoals.weeklyRidesGoal.toString()) }
    var weightText by remember {
        mutableStateOf(currentGoals.riderWeightKg?.let { String.format(Locale.US, "%.0f", it) }.orEmpty())
    }
    var defaultBike by remember { mutableStateOf(currentGoals.defaultBikeName.orEmpty()) }
    var validationError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.goals_settings),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close))
                }
            }

            // Unit system selector
            Text(
                text = "DISPLAY UNITS",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(
                    selected = useMetric,
                    onClick = {
                        if (!useMetric) {
                            val wd = weeklyDistText.toDoubleOrNull()?.let { UnitFormat.milesToKm(it) }
                            val md = monthlyDistText.toDoubleOrNull()?.let { UnitFormat.milesToKm(it) }
                            val we = weeklyElevText.toDoubleOrNull()?.let { UnitFormat.feetToMeters(it) }
                            if (wd != null) weeklyDistText = wd.roundToInt().toString()
                            if (md != null) monthlyDistText = md.roundToInt().toString()
                            if (we != null) weeklyElevText = we.roundToInt().toString()
                            useMetric = true
                        }
                    },
                    label = { Text("Metric (km / m)") },
                    modifier = Modifier.testTag("unit_metric_chip")
                )
                FilterChip(
                    selected = !useMetric,
                    onClick = {
                        if (useMetric) {
                            val wd = weeklyDistText.toDoubleOrNull()?.let { UnitFormat.kmToMiles(it) }
                            val md = monthlyDistText.toDoubleOrNull()?.let { UnitFormat.kmToMiles(it) }
                            val we = weeklyElevText.toDoubleOrNull()?.let { UnitFormat.metersToFeet(it) }
                            if (wd != null) weeklyDistText = wd.roundToInt().toString()
                            if (md != null) monthlyDistText = md.roundToInt().toString()
                            if (we != null) weeklyElevText = we.roundToInt().toString()
                            useMetric = false
                        }
                    },
                    label = { Text("Imperial (mi / ft)") },
                    modifier = Modifier.testTag("unit_imperial_chip")
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = weeklyDistText,
                    onValueChange = { weeklyDistText = it },
                    label = { Text("Weekly (${UnitFormat.distanceUnit(useMetric)})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = monthlyDistText,
                    onValueChange = { monthlyDistText = it },
                    label = { Text("Monthly (${UnitFormat.distanceUnit(useMetric)})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = weeklyElevText,
                    onValueChange = { weeklyElevText = it },
                    label = { Text("Wk Climb (${UnitFormat.elevationUnit(useMetric)})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = weeklyRidesText,
                    onValueChange = { weeklyRidesText = it },
                    label = { Text("Rides / week") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = weightText,
                    onValueChange = { weightText = it },
                    label = { Text("Weight (kg)") },
                    supportingText = { Text("For calorie est.") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = defaultBike,
                    onValueChange = { if (it.length <= 60) defaultBike = it },
                    label = { Text("Default Bike") },
                    singleLine = true,
                    modifier = Modifier.weight(1.4f)
                )
            }

            if (validationError != null) {
                Text(
                    text = validationError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Button(
                onClick = {
                    val wdRaw = weeklyDistText.toDoubleOrNull()
                    val mdRaw = monthlyDistText.toDoubleOrNull()
                    val weRaw = weeklyElevText.toDoubleOrNull() ?: 0.0
                    val wr = weeklyRidesText.toLongOrNull()
                    val wt = weightText.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()

                    if (wdRaw == null || wdRaw <= 0.0) {
                        validationError = "Enter a valid weekly distance target."
                        return@Button
                    }
                    if (mdRaw == null || mdRaw <= 0.0) {
                        validationError = "Enter a valid monthly distance target."
                        return@Button
                    }
                    if (wr == null || wr !in 1L..30L) {
                        validationError = "Weekly rides target must be 1–30."
                        return@Button
                    }
                    val wdKm = (if (useMetric) wdRaw else UnitFormat.milesToKm(wdRaw)).coerceIn(1.0, 2000.0)
                    val mdKm = (if (useMetric) mdRaw else UnitFormat.milesToKm(mdRaw)).coerceIn(1.0, 10000.0)
                    val weM = (if (useMetric) weRaw else UnitFormat.feetToMeters(weRaw)).roundToInt().toLong().coerceIn(0L, 50000L)

                    validationError = null
                    onSave(
                        currentGoals.copy(
                            weeklyDistanceGoalKm = wdKm,
                            monthlyDistanceGoalKm = mdKm,
                            weeklyElevationGoalM = weM,
                            weeklyRidesGoal = wr,
                            useMetricUnits = useMetric,
                            riderWeightKg = wt?.coerceIn(20.0, 250.0),
                            defaultBikeName = defaultBike.trim().takeIf { it.isNotEmpty() }
                        )
                    )
                },
                enabled = !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_goals_button")
            ) {
                Text("Save Goals & Units", style = MaterialTheme.typography.labelLarge)
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Account section
            Column(modifier = Modifier.fillMaxWidth()) {
                if (isGuest) {
                    Text(
                        text = "CLOUD SYNC",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Preview Mode",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Changes here are temporary until you sign in with Google.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = onSignIn,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("goals_sign_in_button")
                    ) {
                        Text(stringResource(R.string.sign_in_google))
                    }
                } else {
                    Text(
                        text = "SIGNED IN ACCOUNT",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = userDisplayName?.takeIf { it.isNotBlank() } ?: "Cyclist",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!userEmail.isNullOrBlank()) {
                        Text(
                            text = userEmail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.sign_out))
                    }
                }
            }
        }
    }
}
