// FILE: app/src/main/java/com/fitai/data/local/entity/UserEntity.kt
package com.fitai.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val email: String,
    val passwordHash: String,
    val age: Int,
    val weightKg: Double,
    val heightCm: Double,
    val goal: String,
    val createdAt: Long = System.currentTimeMillis()
)
