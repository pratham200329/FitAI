// FILE: app/src/main/java/com/fitai/data/repository/DietRepository.kt
package com.fitai.data.repository

import com.fitai.BuildConfig
import com.fitai.data.local.dao.DietPlanDao
import com.fitai.data.local.entity.DietPlanEntity
import com.fitai.data.remote.GroqApiService
import com.fitai.data.remote.model.GroqMessage
import com.fitai.data.remote.model.GroqRequest
import com.fitai.domain.model.DietPlan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DietRepository @Inject constructor(
    private val groqApiService: GroqApiService,
    private val dietPlanDao: DietPlanDao
) {
    private val primaryChatModel = "llama-3.3-70b-versatile"
    private val fallbackChatModel = "llama-3.1-8b-instant"

    fun sendChatCompletion(apiMessages: List<GroqMessage>): Flow<String> = flow {
        val sanitizedMessages = apiMessages
            .map { it.copy(content = it.content.trim()) }
            .filter { it.content.isNotBlank() }

        if (sanitizedMessages.isEmpty()) {
            throw Exception("Message list cannot be empty")
        }

        var request = GroqRequest(
            model = primaryChatModel,
            messages = sanitizedMessages,
            stream = true
        )

        val apiKey = BuildConfig.GROQ_API_KEY
        if (apiKey.isBlank()) {
            throw Exception("Groq API Key is missing. Please add it to gradle.properties")
        }

        var streamResponse = groqApiService
            .getChatCompletionStream("Bearer $apiKey", request)
            .execute()

        if (!streamResponse.isSuccessful && streamResponse.code() == 400 && request.model != fallbackChatModel) {
            request = request.copy(model = fallbackChatModel)
            streamResponse = groqApiService
                .getChatCompletionStream("Bearer $apiKey", request)
                .execute()
        }

        if (streamResponse.isSuccessful) {
            val source = streamResponse.body()?.source() ?: return@flow
            var emitted = false

            while (!source.exhausted()) {
                val line = source.readUtf8Line() ?: break
                if (line.startsWith("data: ")) {
                    val data = line.substring(6)
                    if (data == "[DONE]") break
                    try {
                        val json = JSONObject(data)
                        val choices = json.getJSONArray("choices")
                        if (choices.length() > 0) {
                            val delta = choices.getJSONObject(0).optJSONObject("delta")
                            val content = delta?.optString("content") ?: ""
                            if (content.isNotEmpty()) {
                                emitted = true
                                emit(content)
                            }
                        }
                    } catch (e: Exception) {
                        // Ignore parse errors for partial chunks
                    }
                }
            }

            if (!emitted) {
                val completionResponse = groqApiService.getChatCompletion(
                    authorization = "Bearer $apiKey",
                    request = request.copy(stream = false)
                )

                if (completionResponse.isSuccessful) {
                    val content = completionResponse.body()
                        ?.choices
                        ?.firstOrNull()
                        ?.message
                        ?.content
                        ?.trim()
                        .orEmpty()

                    if (content.isNotEmpty()) {
                        emit(content)
                    }
                }
            }
        } else {
            val detail = extractGroqError(streamResponse.errorBody()?.string())
            val suffix = if (detail.isNullOrBlank()) "" else " - $detail"
            throw Exception("Failed to connect to Groq: ${streamResponse.code()}$suffix")
        }
    }.flowOn(Dispatchers.IO)

    private fun extractGroqError(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        return try {
            val root = JSONObject(raw)
            if (root.has("error")) {
                val errorObject = root.optJSONObject("error")
                errorObject?.optString("message")?.takeIf { it.isNotBlank() }
                    ?: root.optString("error").takeIf { it.isNotBlank() }
            } else {
                root.optString("message").takeIf { it.isNotBlank() }
            }
        } catch (_: Exception) {
            raw.take(240)
        }
    }

    suspend fun savePlan(plan: DietPlan): Long {
        return dietPlanDao.insertDietPlan(
            DietPlanEntity(
                userId = plan.userId,
                title = plan.title,
                duration = plan.duration,
                content = plan.content,
                calories = plan.calories,
                messagesJson = plan.messagesJson,
                createdAt = plan.createdAt
            )
        )
    }

    fun getSavedPlans(userId: Long): Flow<List<DietPlan>> {
        return dietPlanDao.getDietPlansByUserId(userId).map { entities ->
            entities.map {
                DietPlan(
                    id = it.id,
                    userId = it.userId,
                    title = it.title,
                    duration = it.duration,
                    content = it.content,
                    calories = it.calories,
                    messagesJson = it.messagesJson,
                    createdAt = it.createdAt
                )
            }
        }
    }

    suspend fun deletePlan(planId: Long) {
        dietPlanDao.deleteDietPlanById(planId)
    }
}
