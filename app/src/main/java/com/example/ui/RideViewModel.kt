package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ChartMetric
import com.example.data.CycleRide
import com.example.data.CyclingRepository
import com.example.data.DashboardSummary
import com.example.data.RideInput
import com.example.data.RideMetricsCalculator
import com.example.data.RideType
import com.example.data.RiderGoals
import com.example.data.TimeRange
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class RideViewModel(
    private val repository: CyclingRepository,
    val currentUserId: String,
) : ViewModel() {

    val ridesState: StateFlow<UiState<List<CycleRide>>> = repository.observeRides(currentUserId)
        .map<List<CycleRide>, UiState<List<CycleRide>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing rides", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load rides"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val goalsState: StateFlow<RiderGoals> = repository.observeGoals(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing goals", firestoreError ?: error)
            emit(RiderGoals(userId = currentUserId))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = RiderGoals(userId = currentUserId)
        )

    private val _selectedRange = MutableStateFlow(TimeRange.MONTH)
    val selectedRange: StateFlow<TimeRange> = _selectedRange.asStateFlow()

    private val _selectedMetric = MutableStateFlow(ChartMetric.DISTANCE)
    val selectedMetric: StateFlow<ChartMetric> = _selectedMetric.asStateFlow()

    private val _historyQuery = MutableStateFlow("")
    val historyQuery: StateFlow<String> = _historyQuery.asStateFlow()

    private val _historyTypeFilter = MutableStateFlow<RideType?>(null)
    val historyTypeFilter: StateFlow<RideType?> = _historyTypeFilter.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastEvents = _toastEvents.asSharedFlow()

    val summaryState: StateFlow<DashboardSummary> = combine(ridesState, _selectedRange) { state, range ->
        val rides = (state as? UiState.Success)?.data ?: emptyList()
        RideMetricsCalculator.computeSummary(rides, range)
    }.flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = DashboardSummary()
        )

    val filteredHistory: StateFlow<List<CycleRide>> = combine(
        ridesState,
        _historyQuery,
        _historyTypeFilter
    ) { state, query, typeFilter ->
        val rides = (state as? UiState.Success)?.data ?: emptyList()
        val q = query.trim().lowercase()
        rides.filter { ride ->
            val matchesType = typeFilter == null || ride.rideTypeEnum == typeFilter
            val matchesQuery = q.isEmpty() ||
                ride.title.lowercase().contains(q) ||
                (ride.bikeName?.lowercase()?.contains(q) == true) ||
                (ride.routeNotes?.lowercase()?.contains(q) == true) ||
                ride.rideTypeEnum.label.lowercase().contains(q)
            matchesType && matchesQuery
        }
    }.flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    fun selectRange(range: TimeRange) {
        _selectedRange.value = range
    }

    fun selectMetric(metric: ChartMetric) {
        _selectedMetric.value = metric
    }

    fun updateHistoryQuery(query: String) {
        _historyQuery.value = query
    }

    fun selectHistoryTypeFilter(type: RideType?) {
        _historyTypeFilter.value = if (_historyTypeFilter.value == type) null else type
    }

    fun saveRide(rideIdToEdit: String?, input: RideInput, onSuccess: () -> Unit) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = if (rideIdToEdit.isNullOrBlank()) {
                repository.createRide(currentUserId, input)
            } else {
                repository.updateRide(currentUserId, rideIdToEdit, input)
            }
            _isSaving.value = false
            result.onSuccess {
                _toastEvents.tryEmit(if (rideIdToEdit.isNullOrBlank()) "Ride logged" else "Ride updated")
                onSuccess()
            }.onFailure { err ->
                _toastEvents.tryEmit(err.localizedMessage ?: "Failed to save ride")
            }
        }
    }

    fun deleteRide(rideId: String, onSuccess: () -> Unit) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteRide(currentUserId, rideId)
            _isSaving.value = false
            result.onSuccess {
                _toastEvents.tryEmit("Ride deleted")
                onSuccess()
            }.onFailure { err ->
                _toastEvents.tryEmit(err.localizedMessage ?: "Failed to delete ride")
            }
        }
    }

    fun saveGoals(goals: RiderGoals, onSuccess: () -> Unit) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveGoals(currentUserId, goals)
            _isSaving.value = false
            result.onSuccess {
                _toastEvents.tryEmit("Goals updated")
                onSuccess()
            }.onFailure { err ->
                _toastEvents.tryEmit(err.localizedMessage ?: "Failed to update goals")
            }
        }
    }

    fun toggleUnitSystem() {
        val current = goalsState.value
        val next = !current.useMetricUnits
        viewModelScope.launch {
            repository.toggleUnits(currentUserId, current, next)
                .onFailure { err ->
                    _toastEvents.tryEmit(err.localizedMessage ?: "Could not switch units")
                }
        }
    }

    private companion object {
        const val TAG = "RideViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
