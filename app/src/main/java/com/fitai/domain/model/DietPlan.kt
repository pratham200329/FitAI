package com.fitai.domain.model

data class DietPlan(
    val id: Long = 0,
    val userId: Long,
    val title: String,
    val duration: String,
    val content: String,
    val calories: Int,
    val messagesJson: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)
