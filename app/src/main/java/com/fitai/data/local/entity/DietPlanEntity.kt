package com.fitai.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "diet_plans")
data class DietPlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: Long,
    val title: String,
    val duration: String,
    val content: String, // Full chat content or markdown
    val calories: Int,
    val messagesJson: String? = null, // Store ChatMessage list as JSON
    val createdAt: Long = System.currentTimeMillis()
)
