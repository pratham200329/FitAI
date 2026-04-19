// FILE: app/src/main/java/com/fitai/data/remote/model/GroqRequest.kt
package com.fitai.data.remote.model

data class GroqRequest(
    val model: String = "llama-3.3-70b-versatile",
    val messages: List<GroqMessage>,
    val stream: Boolean = true
)
