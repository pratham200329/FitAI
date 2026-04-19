// FILE: app/src/main/java/com/fitai/domain/model/FitnessData.kt
package com.fitai.domain.model

data class FitnessData(
    val steps: Int = 0,
    val calories: Double = 0.0,
    val heartRate: Double = 0.0,
    val sleepHours: Double = 0.0,
    val activeMinutes: Int = 0,
    val distanceKm: Double = 0.0
)

data class DailySteps(val date: Long, val count: Int)
data class DailyCalories(val date: Long, val kcal: Double)
