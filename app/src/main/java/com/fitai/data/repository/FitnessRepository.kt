package com.fitai.data.repository

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.core.content.ContextCompat
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.fitai.data.sensor.StepSensorManager
import com.fitai.domain.model.DailyCalories
import com.fitai.domain.model.DailySteps
import com.fitai.domain.model.FitnessData
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlin.math.max

@Singleton
class FitnessRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val healthConnectClient: HealthConnectClient?,
    private val stepSensorManager: StepSensorManager
) {
    companion object {
        private const val TAG = "FitAI-Health"
    }

    val stepsFlow: StateFlow<Int> = stepSensorManager.stepsFlow

    private val stepsPermission = HealthPermission.getReadPermission(StepsRecord::class)
    private val distancePermission = HealthPermission.getReadPermission(DistanceRecord::class)
    private val caloriesPermission = HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class)

    val permissions = setOf(
        stepsPermission,
        distancePermission,
        caloriesPermission
    )

    init {
        if (!needsActivityRecognitionPermission()) {
            stepSensorManager.startTracking()
        }
    }

    fun needsActivityRecognitionPermission(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACTIVITY_RECOGNITION
            ) != PackageManager.PERMISSION_GRANTED
    }

    fun startStepTracking() {
        if (!needsActivityRecognitionPermission()) {
            stepSensorManager.startTracking()
        }
    }

    fun stopStepTracking() {
        stepSensorManager.stopTracking()
    }

    fun getSensorSteps(): Int = stepSensorManager.getSteps()

    fun getSdkStatus(): Int = HealthConnectClient.getSdkStatus(context)

    suspend fun isHealthConnectAvailable(): Boolean {
        return getSdkStatus() == HealthConnectClient.SDK_AVAILABLE && healthConnectClient != null
    }

    suspend fun hasPermissions(): Boolean {
        val client = healthConnectClient ?: return false
        return try {
            val granted = client.permissionController.getGrantedPermissions()
            val hasAll = granted.containsAll(permissions)
            Log.d(TAG, "hasPermissions(all)=$hasAll granted=$granted required=$permissions")
            hasAll
        } catch (e: Exception) {
            Log.e(TAG, "hasPermissions failed", e)
            false
        }
    }

    suspend fun requestPermissions(activity: Activity) {
        if (activity !is ComponentActivity) return

        withContext(Dispatchers.Main) {
            runCatching {
                val requestPermissionActivityContract =
                    PermissionController.createRequestPermissionResultContract()
                activity.registerForActivityResult(requestPermissionActivityContract) { }
                    .launch(permissions)
            }
            .onFailure { error ->
                Log.e(TAG, "requestPermissions failed", error)
            }
        }
    }

    suspend fun hasAllPermissions(): Boolean {
        val client = healthConnectClient ?: return false
        return try {
            val granted = client.permissionController.getGrantedPermissions()
            val hasAll = granted.containsAll(permissions)
            Log.d(TAG, "hasAllPermissions=$hasAll granted=$granted required=$permissions")
            hasAll
        } catch (e: Exception) {
            Log.e(TAG, "hasAllPermissions failed", e)
            false
        }
    }

    suspend fun hasAnyPermissions(): Boolean {
        return hasPermissions()
    }

    private suspend fun hasPermission(permission: String): Boolean {
        val client = healthConnectClient ?: return false
        return try {
            val granted = client.permissionController.getGrantedPermissions()
            permission in granted
        } catch (_: Exception) {
            false
        }
    }

    private fun todayRange(): TimeRangeFilter {
        val start = LocalDate.now()
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
        val end = Instant.now()
        return TimeRangeFilter.between(start, end)
    }

    suspend fun getTodaySteps(): Int {
        val healthConnectSteps = readHealthConnectSteps()
        val sensorSteps = stepSensorManager.getSteps()
        val result = if (healthConnectSteps > 0) {
            max(healthConnectSteps, sensorSteps)
        } else {
            sensorSteps
        }

        Log.d(
            TAG,
            "getTodaySteps result=$result healthConnectSteps=$healthConnectSteps sensorSteps=$sensorSteps"
        )
        return result
    }

    private suspend fun readHealthConnectSteps(): Int {
        val client = healthConnectClient ?: return 0
        if (!isHealthConnectAvailable()) return 0
        if (!hasPermission(stepsPermission)) {
            Log.d(TAG, "readHealthConnectSteps skipped: permission missing")
            return 0
        }

        return try {
            val response = client.readRecords(
                ReadRecordsRequest(
                    recordType = StepsRecord::class,
                    timeRangeFilter = todayRange()
                )
            )
            val total = response.records.sumOf { it.count }.toInt()
            Log.d(TAG, "readHealthConnectSteps records=${response.records.size} total=$total")
            total
        } catch (e: Exception) {
            Log.e(TAG, "readHealthConnectSteps failed", e)
            0
        }
    }

    suspend fun getTodayCalories(): Int {
        return getTodayCaloriesValue().toInt()
    }

    suspend fun getTodayCaloriesValue(): Double {
        val client = healthConnectClient ?: return 0.0
        if (!isHealthConnectAvailable()) return 0.0
        if (!hasPermission(caloriesPermission)) {
            Log.d(TAG, "getTodayCaloriesValue skipped: permission missing")
            return 0.0
        }

        return try {
            val response = client.readRecords(
                ReadRecordsRequest(
                    recordType = TotalCaloriesBurnedRecord::class,
                    timeRangeFilter = todayRange()
                )
            )
            val total = response.records.sumOf { it.energy.inKilocalories }
            Log.d(TAG, "getTodayCaloriesValue records=${response.records.size} total=$total")
            total
        } catch (e: Exception) {
            Log.e(TAG, "getTodayCaloriesValue failed", e)
            0.0
        }
    }

    suspend fun getDistance(): Double {
        val client = healthConnectClient ?: return 0.0
        if (!isHealthConnectAvailable()) return 0.0
        if (!hasPermission(distancePermission)) {
            Log.d(TAG, "getDistance skipped: permission missing")
            return 0.0
        }

        return try {
            val response = client.readRecords(
                ReadRecordsRequest(
                    recordType = DistanceRecord::class,
                    timeRangeFilter = todayRange()
                )
            )
            val total = response.records.sumOf { it.distance.inMeters } / 1000.0
            Log.d(TAG, "getDistance records=${response.records.size} totalKm=$total")
            total
        } catch (e: Exception) {
            Log.e(TAG, "getDistance failed", e)
            0.0
        }
    }

    suspend fun getTodayFitnessData(): Result<FitnessData> {
        val steps = getTodaySteps()
        val calories = getTodayCaloriesValue()
        val distance = getDistance()

        return Result.success(
            FitnessData(
                steps = steps,
                calories = calories,
                heartRate = 0.0,
                sleepHours = 0.0,
                activeMinutes = 0,
                distanceKm = distance
            )
        )
    }

    suspend fun getWeeklySteps(): Result<List<DailySteps>> {
        val client = healthConnectClient ?: return Result.success(defaultWeeklySteps())
        if (!hasPermissions()) return Result.success(defaultWeeklySteps())

        return try {
            val list = mutableListOf<DailySteps>()
            for (i in 6 downTo 0) {
                val day = LocalDate.now().minusDays(i.toLong())
                val steps = client.aggregate(
                    AggregateRequest(
                        metrics = setOf(StepsRecord.COUNT_TOTAL),
                        timeRangeFilter = TimeRangeFilter.between(startOfDay(day), endOfDay(day))
                    )
                )[StepsRecord.COUNT_TOTAL] ?: 0L
                list.add(DailySteps(startOfDay(day).toEpochMilli(), steps.toInt()))
            }
            Result.success(list)
        } catch (_: Exception) {
            Result.success(defaultWeeklySteps())
        }
    }

    suspend fun getWeeklyCalories(): Result<List<DailyCalories>> {
        val client = healthConnectClient ?: return Result.success(defaultWeeklyCalories())
        if (!hasPermissions()) return Result.success(defaultWeeklyCalories())

        return try {
            val list = mutableListOf<DailyCalories>()
            for (i in 6 downTo 0) {
                val day = LocalDate.now().minusDays(i.toLong())
                val aggregateResult = client.aggregate(
                    AggregateRequest(
                        metrics = setOf(TotalCaloriesBurnedRecord.ENERGY_TOTAL),
                        timeRangeFilter = TimeRangeFilter.between(startOfDay(day), endOfDay(day))
                    )
                )
                val totalCalories = aggregateResult[TotalCaloriesBurnedRecord.ENERGY_TOTAL]?.inKilocalories ?: 0.0
                val calories = totalCalories
                list.add(DailyCalories(startOfDay(day).toEpochMilli(), calories))
            }
            Result.success(list)
        } catch (_: Exception) {
            Result.success(defaultWeeklyCalories())
        }
    }

    private fun startOfDay(day: LocalDate): Instant {
        return day.atStartOfDay(ZoneId.systemDefault()).toInstant()
    }

    private fun endOfDay(day: LocalDate): Instant {
        return day.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().minusMillis(1)
    }

    private fun defaultWeeklySteps(): List<DailySteps> {
        return (6 downTo 0).map { offset ->
            val day = LocalDate.now().minusDays(offset.toLong())
            DailySteps(startOfDay(day).toEpochMilli(), 0)
        }
    }

    private fun defaultWeeklyCalories(): List<DailyCalories> {
        return (6 downTo 0).map { offset ->
            val day = LocalDate.now().minusDays(offset.toLong())
            DailyCalories(startOfDay(day).toEpochMilli(), 0.0)
        }
    }
}
