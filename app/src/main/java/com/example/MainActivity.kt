package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.performSignOut
import com.example.data.ChartMetric
import com.example.data.CycleRide
import com.example.data.CyclingRepository
import com.example.data.PreviewSampleData
import com.example.data.RideMetricsCalculator
import com.example.data.RideType
import com.example.data.TimeRange
import com.example.ui.RideViewModel
import com.example.ui.UiState
import com.example.ui.components.RideDetailBottomSheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.GoalsBottomSheet
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.LogRideBottomSheet
import com.example.ui.screens.ProgressScreen
import com.example.ui.theme.RideitTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import java.util.UUID

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RideitTheme {
                RideitApp()
            }
        }
    }
}

private enum class AppTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    DASHBOARD(R.string.nav_dashboard, Icons.Rounded.Dashboard, Icons.Outlined.Dashboard, "tab_dashboard"),
    PROGRESS(R.string.nav_progress, Icons.Rounded.ShowChart, Icons.Outlined.ShowChart, "tab_progress"),
    HISTORY(R.string.nav_history, Icons.Rounded.History, Icons.Outlined.History, "tab_history"),
}

@Composable
private fun RideitApp() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var showAuthScreen by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) {
                showAuthScreen = false
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    when {
        user != null -> {
            key(user.uid) {
                AuthenticatedShell(
                    currentUserId = user.uid,
                    userDisplayName = user.displayName,
                    userEmail = user.email,
                )
            }
        }

        showAuthScreen -> {
            BackHandler { showAuthScreen = false }
            AuthScreen(
                onAuthSuccess = {
                    currentUser = Firebase.auth.currentUser
                    showAuthScreen = false
                },
                onContinuePreview = { showAuthScreen = false }
            )
        }

        else -> {
            PreviewShell(
                onOpenSignIn = { showAuthScreen = true }
            )
        }
    }
}

@Composable
private fun PreviewShell(
    onOpenSignIn: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    // Pure in-memory preview state — ZERO Firestore access while unauthenticated
    var rides by remember { mutableStateOf(PreviewSampleData.sampleRides()) }
    var goals by remember { mutableStateOf(PreviewSampleData.sampleGoals()) }
    var selectedRange by remember { mutableStateOf(TimeRange.MONTH) }
    var selectedMetric by remember { mutableStateOf(ChartMetric.DISTANCE) }
    var historyQuery by remember { mutableStateOf("") }
    var historyTypeFilter by remember { mutableStateOf<RideType?>(null) }

    val sortedRides = remember(rides) {
        rides.sortedByDescending { it.rideDateEpochMs }
    }
    val summary = remember(sortedRides, selectedRange) {
        RideMetricsCalculator.computeSummary(sortedRides, selectedRange)
    }
    val filteredHistory = remember(sortedRides, historyQuery, historyTypeFilter) {
        val q = historyQuery.trim().lowercase()
        sortedRides.filter { ride ->
            val matchesType = historyTypeFilter == null || ride.rideTypeEnum == historyTypeFilter
            val matchesQuery = q.isEmpty() ||
                ride.title.lowercase().contains(q) ||
                (ride.bikeName?.lowercase()?.contains(q) == true) ||
                (ride.routeNotes?.lowercase()?.contains(q) == true) ||
                ride.rideTypeEnum.label.lowercase().contains(q)
            matchesType && matchesQuery
        }
    }

    var currentTab by remember { mutableStateOf(AppTab.DASHBOARD) }
    var showLogSheet by remember { mutableStateOf(false) }
    var rideToEdit by remember { mutableStateOf<CycleRide?>(null) }
    var selectedRideDetail by remember { mutableStateOf<CycleRide?>(null) }
    var showGoalsSheet by remember { mutableStateOf(false) }

    BackHandler(enabled = currentTab != AppTab.DASHBOARD && !showLogSheet && selectedRideDetail == null && !showGoalsSheet) {
        currentTab = AppTab.DASHBOARD
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 840.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = {
                        rideToEdit = null
                        showLogSheet = true
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    icon = { Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.cd_log_ride)) },
                    text = { Text(stringResource(R.string.log_ride)) },
                    modifier = Modifier.testTag("fab_log_ride")
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                    indicatorColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    // Subtle non-blocking preview banner keeping Google Sign-In one tap away
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CloudOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Preview mode · Sample rides",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            TextButton(
                                onClick = onOpenSignIn,
                                modifier = Modifier.testTag("preview_sign_in_button")
                            ) {
                                Text(
                                    text = "Sign in",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        when (currentTab) {
                            AppTab.DASHBOARD -> DashboardScreen(
                                riderName = "Rider",
                                rides = sortedRides,
                                goals = goals,
                                summary = summary,
                                selectedRange = selectedRange,
                                selectedMetric = selectedMetric,
                                onSelectRange = { selectedRange = it },
                                onSelectMetric = { selectedMetric = it },
                                onToggleUnits = {
                                    goals = goals.copy(useMetricUnits = !goals.useMetricUnits)
                                },
                                onOpenGoals = { showGoalsSheet = true },
                                onLogRide = {
                                    rideToEdit = null
                                    showLogSheet = true
                                },
                                onViewAllRides = { currentTab = AppTab.HISTORY },
                                onRideClick = { selectedRideDetail = it }
                            )

                            AppTab.PROGRESS -> ProgressScreen(
                                rides = sortedRides,
                                goals = goals,
                                summary = summary,
                                onLogRide = {
                                    rideToEdit = null
                                    showLogSheet = true
                                }
                            )

                            AppTab.HISTORY -> HistoryScreen(
                                allRidesCount = rides.size,
                                filteredRides = filteredHistory,
                                goals = goals,
                                query = historyQuery,
                                activeTypeFilter = historyTypeFilter,
                                onQueryChange = { historyQuery = it },
                                onSelectTypeFilter = { type ->
                                    historyTypeFilter = if (historyTypeFilter == type) null else type
                                },
                                onRideClick = { selectedRideDetail = it },
                                onLogRide = {
                                    rideToEdit = null
                                    showLogSheet = true
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showLogSheet) {
        LogRideBottomSheet(
            existingRide = rideToEdit,
            goals = goals,
            recentBikes = summary.recentBikes,
            isSaving = false,
            onDismiss = {
                showLogSheet = false
                rideToEdit = null
            },
            onSave = { idToEdit, input ->
                val newRide = CycleRide(
                    id = idToEdit ?: "preview_${UUID.randomUUID()}",
                    userId = "preview_guest",
                    title = input.title,
                    rideType = input.rideType.name,
                    rideDateEpochMs = input.rideDateEpochMs,
                    distanceKm = input.distanceKm,
                    durationMinutes = input.durationMinutes,
                    avgSpeedKmh = input.avgSpeedKmh,
                    maxSpeedKmh = input.maxSpeedKmh,
                    elevationGainM = input.elevationGainM,
                    caloriesBurned = input.caloriesBurned,
                    avgHeartRateBpm = input.avgHeartRateBpm,
                    maxHeartRateBpm = input.maxHeartRateBpm,
                    avgCadenceRpm = input.avgCadenceRpm,
                    avgPowerWatts = input.avgPowerWatts,
                    effortRating = input.effortRating,
                    weather = input.weather.name,
                    surface = input.surface.name,
                    bikeName = input.bikeName,
                    routeNotes = input.routeNotes,
                )
                rides = if (idToEdit == null) {
                    listOf(newRide) + rides
                } else {
                    rides.map { if (it.id == idToEdit) newRide else it }
                }
                showLogSheet = false
                rideToEdit = null
                selectedRideDetail = null
                scope.launch {
                    snackbarHostState.showSnackbar(
                        if (idToEdit == null) "Added to preview (sign in to save)" else "Updated in preview"
                    )
                }
            }
        )
    }

    selectedRideDetail?.let { ride ->
        RideDetailBottomSheet(
            ride = ride,
            useMetricUnits = goals.useMetricUnits,
            isBusy = false,
            onDismiss = { selectedRideDetail = null },
            onEdit = {
                rideToEdit = ride
                selectedRideDetail = null
                showLogSheet = true
            },
            onDelete = {
                rides = rides.filterNot { it.id == ride.id }
                selectedRideDetail = null
                scope.launch {
                    snackbarHostState.showSnackbar("Removed from preview")
                }
            }
        )
    }

    if (showGoalsSheet) {
        GoalsBottomSheet(
            currentGoals = goals,
            userDisplayName = "Preview Rider",
            userEmail = null,
            isSaving = false,
            isGuest = true,
            onDismiss = { showGoalsSheet = false },
            onSave = { updated ->
                goals = updated
                showGoalsSheet = false
                scope.launch {
                    snackbarHostState.showSnackbar("Updated in preview")
                }
            },
            onSignOut = {},
            onSignIn = {
                showGoalsSheet = false
                onOpenSignIn()
            }
        )
    }
}

@Composable
private fun AuthenticatedShell(
    currentUserId: String,
    userDisplayName: String?,
    userEmail: String?,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: RideViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                RideViewModel(CyclingRepository(db), currentUserId)
            }
        }
    )

    val ridesUiState by viewModel.ridesState.collectAsStateWithLifecycle()
    val goals by viewModel.goalsState.collectAsStateWithLifecycle()
    val summary by viewModel.summaryState.collectAsStateWithLifecycle()
    val selectedRange by viewModel.selectedRange.collectAsStateWithLifecycle()
    val selectedMetric by viewModel.selectedMetric.collectAsStateWithLifecycle()
    val historyQuery by viewModel.historyQuery.collectAsStateWithLifecycle()
    val historyTypeFilter by viewModel.historyTypeFilter.collectAsStateWithLifecycle()
    val filteredHistory by viewModel.filteredHistory.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(AppTab.DASHBOARD) }
    var showLogSheet by remember { mutableStateOf(false) }
    var rideToEdit by remember { mutableStateOf<CycleRide?>(null) }
    var selectedRideDetail by remember { mutableStateOf<CycleRide?>(null) }
    var showGoalsSheet by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.toastEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Back navigation from secondary tabs returns to Dashboard
    BackHandler(enabled = currentTab != AppTab.DASHBOARD && !showLogSheet && selectedRideDetail == null && !showGoalsSheet) {
        currentTab = AppTab.DASHBOARD
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 840.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = {
                        rideToEdit = null
                        showLogSheet = true
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    icon = { Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.cd_log_ride)) },
                    text = { Text(stringResource(R.string.log_ride)) },
                    modifier = Modifier.testTag("fab_log_ride")
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                    indicatorColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    when (val state = ridesUiState) {
                        is UiState.Loading -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            }
                        }

                        is UiState.Error -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }

                        is UiState.Success -> {
                            val rides = state.data
                            when (currentTab) {
                                AppTab.DASHBOARD -> DashboardScreen(
                                    riderName = userDisplayName.orEmpty(),
                                    rides = rides,
                                    goals = goals,
                                    summary = summary,
                                    selectedRange = selectedRange,
                                    selectedMetric = selectedMetric,
                                    onSelectRange = viewModel::selectRange,
                                    onSelectMetric = viewModel::selectMetric,
                                    onToggleUnits = viewModel::toggleUnitSystem,
                                    onOpenGoals = { showGoalsSheet = true },
                                    onLogRide = {
                                        rideToEdit = null
                                        showLogSheet = true
                                    },
                                    onViewAllRides = { currentTab = AppTab.HISTORY },
                                    onRideClick = { selectedRideDetail = it }
                                )

                                AppTab.PROGRESS -> ProgressScreen(
                                    rides = rides,
                                    goals = goals,
                                    summary = summary,
                                    onLogRide = {
                                        rideToEdit = null
                                        showLogSheet = true
                                    }
                                )

                                AppTab.HISTORY -> HistoryScreen(
                                    allRidesCount = rides.size,
                                    filteredRides = filteredHistory,
                                    goals = goals,
                                    query = historyQuery,
                                    activeTypeFilter = historyTypeFilter,
                                    onQueryChange = viewModel::updateHistoryQuery,
                                    onSelectTypeFilter = viewModel::selectHistoryTypeFilter,
                                    onRideClick = { selectedRideDetail = it },
                                    onLogRide = {
                                        rideToEdit = null
                                        showLogSheet = true
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showLogSheet) {
        LogRideBottomSheet(
            existingRide = rideToEdit,
            goals = goals,
            recentBikes = summary.recentBikes,
            isSaving = isSaving,
            onDismiss = {
                showLogSheet = false
                rideToEdit = null
            },
            onSave = { idToEdit, input ->
                viewModel.saveRide(idToEdit, input) {
                    showLogSheet = false
                    rideToEdit = null
                    selectedRideDetail = null
                }
            }
        )
    }

    selectedRideDetail?.let { ride ->
        RideDetailBottomSheet(
            ride = ride,
            useMetricUnits = goals.useMetricUnits,
            isBusy = isSaving,
            onDismiss = { selectedRideDetail = null },
            onEdit = {
                rideToEdit = ride
                selectedRideDetail = null
                showLogSheet = true
            },
            onDelete = {
                viewModel.deleteRide(ride.id) {
                    selectedRideDetail = null
                }
            }
        )
    }

    if (showGoalsSheet) {
        GoalsBottomSheet(
            currentGoals = goals,
            userDisplayName = userDisplayName,
            userEmail = userEmail,
            isSaving = isSaving,
            onDismiss = { showGoalsSheet = false },
            onSave = { updated ->
                viewModel.saveGoals(updated) {
                    showGoalsSheet = false
                }
            },
            onSignOut = {
                showGoalsSheet = false
                performSignOut(credentialManager, scope)
            }
        )
    }
}
