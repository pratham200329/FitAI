package com.fitai.data.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Singleton
class StepSensorManager @Inject constructor(
    @ApplicationContext private val context: Context
) : SensorEventListener {

    companion object {
        private const val TAG = "FitAI-Sensor"
        private const val PREFS_NAME = "fitai_step_sensor"
        private const val KEY_DATE = "key_date"
        private const val KEY_BASELINE = "key_baseline"
        private const val KEY_STEPS = "key_steps"
    }

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val stepCounterSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _stepsFlow = MutableStateFlow(loadStoredSteps())
    val stepsFlow: StateFlow<Int> = _stepsFlow.asStateFlow()

    private var isTracking = false

    fun startTracking() {
        if (isTracking) return

        val sensor = stepCounterSensor
        if (sensor == null) {
            Log.w(TAG, "Step counter sensor not available")
            return
        }

        isTracking = try {
            sensorManager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_NORMAL)
        } catch (se: SecurityException) {
            Log.e(TAG, "Missing ACTIVITY_RECOGNITION permission", se)
            false
        }
    }

    fun stopTracking() {
        if (!isTracking) return
        sensorManager.unregisterListener(this)
        isTracking = false
    }

    fun getSteps(): Int = _stepsFlow.value

    override fun onSensorChanged(event: SensorEvent?) {
        val totalSinceBoot = event?.values?.firstOrNull() ?: return
        val today = LocalDate.now().toString()

        val storedDate = prefs.getString(KEY_DATE, null)
        var baseline = prefs.getFloat(KEY_BASELINE, -1f)

        if (storedDate != today || baseline < 0f || totalSinceBoot < baseline) {
            baseline = totalSinceBoot
            prefs.edit()
                .putString(KEY_DATE, today)
                .putFloat(KEY_BASELINE, baseline)
                .putInt(KEY_STEPS, 0)
                .apply()
            _stepsFlow.value = 0
            return
        }

        val todaySteps = (totalSinceBoot - baseline).coerceAtLeast(0f).toInt()
        if (todaySteps != _stepsFlow.value) {
            _stepsFlow.value = todaySteps
            prefs.edit().putInt(KEY_STEPS, todaySteps).apply()
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun loadStoredSteps(): Int {
        val today = LocalDate.now().toString()
        val storedDate = prefs.getString(KEY_DATE, null)

        return if (storedDate == today) {
            prefs.getInt(KEY_STEPS, 0)
        } else {
            prefs.edit()
                .putString(KEY_DATE, today)
                .putFloat(KEY_BASELINE, -1f)
                .putInt(KEY_STEPS, 0)
                .apply()
            0
        }
    }
}
