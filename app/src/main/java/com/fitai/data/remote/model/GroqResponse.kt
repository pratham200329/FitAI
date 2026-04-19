// FILE: app/src/main/java/com/fitai/data/remote/model/GroqResponse.kt
package com.fitai.data.remote.model

import com.google.gson.annotations.SerializedName

data class GroqResponse(
    val id: String,
    val choices: List<Choice>
)

data class Choice(
    val delta: Delta?,
    val message: GroqMessage?,
    @SerializedName("finish_reason") val finishReason: String?
)

data class Delta(
    val content: String?
)
