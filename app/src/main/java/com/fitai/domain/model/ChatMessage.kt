// FILE: app/src/main/java/com/fitai/domain/model/ChatMessage.kt
package com.fitai.domain.model

data class ChatMessage(
    val content: String,
    val isUser: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)
