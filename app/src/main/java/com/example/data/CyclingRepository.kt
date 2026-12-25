package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CyclingRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google before saving rides.")
        if (expectedUserId != null && uid != expectedUserId) {
            throw IllegalStateException("Signed-in account changed; please try again.")
        }
        return uid
    }

    fun observeRides(userId: String): Flow<List<CycleRide>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/rides"
        emitAll(
            db.collection("users").document(userId).collection("rides")
                .orderBy("rideDateEpochMs", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CycleRide::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeGoals(userId: String): Flow<RiderGoals> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/goals/targets"
        emitAll(
            db.collection("users").document(userId).collection("goals").document("targets")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            RiderGoals::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: RiderGoals(userId = userId)
                    } else {
                        RiderGoals(userId = userId)
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createRide(userId: String, input: RideInput): Result<Unit> {
        var docPath = "users/$userId/rides"
        return try {
            val uid = requireUserId(userId)
            val validated = validateRideInput(input)
            val docRef = db.collection("users").document(uid).collection("rides").document()
            docPath = docRef.path
            val payload = buildRideCreateMap(uid, validated)
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateRide(userId: String, rideId: String, input: RideInput): Result<Unit> {
        val docPath = "users/$userId/rides/$rideId"
        return try {
            val uid = requireUserId(userId)
            require(rideId.isNotBlank()) { "Ride ID must not be blank" }
            val validated = validateRideInput(input)
            val docRef = db.collection("users").document(uid).collection("rides").document(rideId)
            val updates = buildRideUpdateMap(validated)
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteRide(userId: String, rideId: String): Result<Unit> {
        val docPath = "users/$userId/rides/$rideId"
        return try {
            val uid = requireUserId(userId)
            require(rideId.isNotBlank()) { "Ride ID must not be blank" }
            db.collection("users").document(uid).collection("rides").document(rideId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveGoals(userId: String, goals: RiderGoals): Result<Unit> {
        val docPath = "users/$userId/goals/targets"
        return try {
            val uid = requireUserId(userId)
            val weeklyDist = goals.weeklyDistanceGoalKm.coerceIn(1.0, 2000.0)
            val monthlyDist = goals.monthlyDistanceGoalKm.coerceIn(1.0, 10000.0)
            val weeklyElev = goals.weeklyElevationGoalM.coerceIn(0L, 50000L)
            val weeklyRides = goals.weeklyRidesGoal.coerceIn(1L, 30L)
            val weight = goals.riderWeightKg?.coerceIn(20.0, 250.0)
            val bike = goals.defaultBikeName?.trim()?.take(60)?.takeIf { it.isNotEmpty() }

            val docRef = db.collection("users").document(uid).collection("goals").document("targets")
            val existingSnap = docRef.get().await()

            if (existingSnap.exists()) {
                val updateMap = mutableMapOf<String, Any>(
                    "weeklyDistanceGoalKm" to weeklyDist,
                    "monthlyDistanceGoalKm" to monthlyDist,
                    "weeklyElevationGoalM" to weeklyElev,
                    "weeklyRidesGoal" to weeklyRides,
                    "useMetricUnits" to goals.useMetricUnits,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (weight != null) updateMap["riderWeightKg"] = weight
                if (bike != null) updateMap["defaultBikeName"] = bike
                docRef.update(updateMap).await()
            } else {
                val createMap = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "weeklyDistanceGoalKm" to weeklyDist,
                    "monthlyDistanceGoalKm" to monthlyDist,
                    "weeklyElevationGoalM" to weeklyElev,
                    "weeklyRidesGoal" to weeklyRides,
                    "useMetricUnits" to goals.useMetricUnits,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (weight != null) createMap["riderWeightKg"] = weight
                if (bike != null) createMap["defaultBikeName"] = bike
                docRef.set(createMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleUnits(userId: String, currentGoals: RiderGoals, useMetric: Boolean): Result<Unit> {
        return saveGoals(userId, currentGoals.copy(useMetricUnits = useMetric))
    }

    private fun validateRideInput(input: RideInput): RideInput {
        val cleanTitle = input.title.trim()
        require(cleanTitle.isNotEmpty() && cleanTitle.length <= 80) {
            "Ride title must be between 1 and 80 characters."
        }
        require(input.rideDateEpochMs > 0L) { "Please select a valid ride date." }
        require(input.distanceKm > 0.0 && input.distanceKm <= 1500.0) {
            "Distance must be between 0.1 and 1,500 km."
        }
        require(input.durationMinutes > 0.0 && input.durationMinutes <= 2880.0) {
            "Duration must be between 1 and 2,880 minutes."
        }
        require(input.avgSpeedKmh in 0.0..120.0) { "Average speed must be between 0 and 120 km/h." }
        input.maxSpeedKmh?.let { require(it in 0.0..160.0) { "Max speed must be between 0 and 160 km/h." } }
        require(input.elevationGainM in 0L..30000L) { "Elevation must be between 0 and 30,000 m." }
        require(input.caloriesBurned in 0L..25000L) { "Calories must be between 0 and 25,000 kcal." }
        input.avgHeartRateBpm?.let { require(it in 0L..250L) { "Average HR must be 0–250 bpm." } }
        input.maxHeartRateBpm?.let { require(it in 0L..260L) { "Max HR must be 0–260 bpm." } }
        input.avgCadenceRpm?.let { require(it in 0L..200L) { "Cadence must be 0–200 rpm." } }
        input.avgPowerWatts?.let { require(it in 0L..2500L) { "Power must be 0–2,500 W." } }
        require(input.effortRating in 1L..10L) { "Effort rating must be 1–10." }

        return input.copy(
            title = cleanTitle,
            bikeName = input.bikeName?.trim()?.take(60)?.takeIf { it.isNotEmpty() },
            routeNotes = input.routeNotes?.trim()?.take(1000)?.takeIf { it.isNotEmpty() },
        )
    }

    @Suppress("UNCHECKED_CAST")
    private fun buildRideCreateMap(uid: String, input: RideInput): Map<String, Any> {
        return mapOf(
            "userId" to uid,
            "title" to input.title,
            "rideType" to input.rideType.name,
            "rideDateEpochMs" to input.rideDateEpochMs,
            "distanceKm" to input.distanceKm,
            "durationMinutes" to input.durationMinutes,
            "avgSpeedKmh" to input.avgSpeedKmh,
            "maxSpeedKmh" to input.maxSpeedKmh,
            "elevationGainM" to input.elevationGainM,
            "caloriesBurned" to input.caloriesBurned,
            "avgHeartRateBpm" to input.avgHeartRateBpm,
            "maxHeartRateBpm" to input.maxHeartRateBpm,
            "avgCadenceRpm" to input.avgCadenceRpm,
            "avgPowerWatts" to input.avgPowerWatts,
            "effortRating" to input.effortRating,
            "weather" to input.weather.name,
            "surface" to input.surface.name,
            "bikeName" to input.bikeName,
            "routeNotes" to input.routeNotes,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null } as Map<String, Any>
    }

    @Suppress("UNCHECKED_CAST")
    private fun buildRideUpdateMap(input: RideInput): Map<String, Any> {
        // Optional fields cleared by the user are deleted cleanly via FieldValue.delete()
        return mapOf(
            "title" to input.title,
            "rideType" to input.rideType.name,
            "rideDateEpochMs" to input.rideDateEpochMs,
            "distanceKm" to input.distanceKm,
            "durationMinutes" to input.durationMinutes,
            "avgSpeedKmh" to input.avgSpeedKmh,
            "maxSpeedKmh" to (input.maxSpeedKmh ?: FieldValue.delete()),
            "elevationGainM" to input.elevationGainM,
            "caloriesBurned" to input.caloriesBurned,
            "avgHeartRateBpm" to (input.avgHeartRateBpm ?: FieldValue.delete()),
            "maxHeartRateBpm" to (input.maxHeartRateBpm ?: FieldValue.delete()),
            "avgCadenceRpm" to (input.avgCadenceRpm ?: FieldValue.delete()),
            "avgPowerWatts" to (input.avgPowerWatts ?: FieldValue.delete()),
            "effortRating" to input.effortRating,
            "weather" to input.weather.name,
            "surface" to input.surface.name,
            "bikeName" to (input.bikeName ?: FieldValue.delete()),
            "routeNotes" to (input.routeNotes ?: FieldValue.delete()),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
    }
}

data class RideInput(
    val title: String,
    val rideType: RideType,
    val rideDateEpochMs: Long,
    val distanceKm: Double,
    val durationMinutes: Double,
    val avgSpeedKmh: Double,
    val maxSpeedKmh: Double? = null,
    val elevationGainM: Long,
    val caloriesBurned: Long,
    val avgHeartRateBpm: Long? = null,
    val maxHeartRateBpm: Long? = null,
    val avgCadenceRpm: Long? = null,
    val avgPowerWatts: Long? = null,
    val effortRating: Long,
    val weather: WeatherCondition,
    val surface: SurfaceType,
    val bikeName: String? = null,
    val routeNotes: String? = null,
)
