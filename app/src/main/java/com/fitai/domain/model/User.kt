// FILE: app/src/main/java/com/fitai/domain/model/User.kt
package com.fitai.domain.model

data class User(
    val id: Long,
    val name: String,
    val email: String,
    val age: Int,
    val weightKg: Double,
    val heightCm: Double,
    val goal: String
)
