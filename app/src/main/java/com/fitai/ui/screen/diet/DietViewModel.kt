package com.fitai.ui.screen.diet

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fitai.data.repository.AuthRepository
import com.fitai.data.repository.DietRepository
import com.fitai.data.repository.FitnessRepository
import com.fitai.data.remote.model.GroqMessage
import com.fitai.domain.model.ChatMessage
import com.fitai.domain.model.DietPlan
import com.fitai.util.DietPlanFormatUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

@HiltViewModel
class DietViewModel @Inject constructor(
    private val dietRepository: DietRepository,
    private val authRepository: AuthRepository,
    private val fitnessRepository: FitnessRepository
) : ViewModel() {

    companion object {
        private val PLAN_KEYWORDS = listOf("diet", "plan", "meal", "nutrition")
        private const val SYSTEM_PROMPT =
            "You are a professional fitness coach and nutritionist.\n" +
                "Answer user questions naturally.\n" +
                "Only generate diet plan if user explicitly asks for it.\n" +
                "Otherwise reply conversationally."
        private const val STRICT_TEMPLATE_PROMPT =
            "When generating a diet plan, output ONLY plain text in this exact structure for 7 days: " +
                "Day 1, Breakfast:, Lunch:, Dinner:, Snacks:, then Day 2 ... Day 7 with same meal labels. " +
                "Do not include markdown, bullets, tables, or extra commentary."

        @Volatile
        private var cachedMessages: List<ChatMessage> = emptyList()

        private fun defaultMessages(): List<ChatMessage> {
            return listOf(
                ChatMessage(
                    content = "Hello! I am your FitAI nutritionist. Ask anything about your health and fitness.",
                    isUser = false
                )
            )
        }

        private fun initialMessages(): List<ChatMessage> {
            return if (cachedMessages.isEmpty()) defaultMessages() else cachedMessages
        }
    }

    private val _messages = MutableStateFlow<List<ChatMessage>>(initialMessages())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _isTyping = MutableStateFlow(false)
    val isTyping: StateFlow<Boolean> = _isTyping.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _saveStatus = MutableStateFlow<String?>(null)
    val saveStatus: StateFlow<String?> = _saveStatus.asStateFlow()

    init {
        persistMessages(_messages.value)
        viewModelScope.launch {
            runCatching { authRepository.getLoggedInUserId().first() }
            runCatching { fitnessRepository.getTodayFitnessData() }
        }
    }

    fun sendMessage(text: String) {
        val userInput = text.trim()
        if (userInput.isEmpty() || _isTyping.value) return

        appendMessage(ChatMessage(content = userInput, isUser = true))
        _error.value = null
        _isTyping.value = true

        viewModelScope.launch {
            try {
                val apiMessages = buildApiMessages(userInput)
                val aiResponse = requestAssistantResponse(apiMessages)

                if (aiResponse.isBlank()) {
                    _error.value = "Empty response from assistant"
                    appendMessage(
                        ChatMessage(
                            content = "I could not generate a response right now. Please try again.",
                            isUser = false
                        )
                    )
                } else {
                    val normalizedResponse = if (containsDietIntent(userInput)) {
                        DietPlanFormatUtils.toStrictTemplate(aiResponse)
                    } else {
                        aiResponse
                    }
                    appendTypedAssistantMessage(normalizedResponse)
                }
            } catch (e: Exception) {
                _error.value = e.message ?: "Failed to generate a response"
                appendMessage(
                    ChatMessage(
                        content = "I hit an error while generating your plan. Please try again.",
                        isUser = false
                    )
                )
            } finally {
                _isTyping.value = false
            }
        }
    }

    fun clearSaveStatus() {
        _saveStatus.value = null
    }

    fun saveLatestDietPlan() {
        if (_isTyping.value) return

        viewModelScope.launch {
            val latestAssistant = _messages.value.lastOrNull { !it.isUser && it.content.isNotBlank() }
            if (latestAssistant == null || latestAssistant.content.length < 40) {
                _saveStatus.value = "No diet plan found to save yet."
                return@launch
            }

            val userId = authRepository.getLoggedInUserId().first()
            if (userId == -1L) {
                _saveStatus.value = "Please login again to save your plan."
                return@launch
            }

            val user = authRepository.getUserByIdSync(userId)
            val goal = user?.goal?.takeIf { it.isNotBlank() } ?: "Personal"
            val title = "${goal} Diet Plan"
            val strictContent = DietPlanFormatUtils.toStrictTemplate(latestAssistant.content)
            val duration = if (Regex("""day\s*7""", RegexOption.IGNORE_CASE).containsMatchIn(strictContent)) {
                "7 days"
            } else {
                "Custom"
            }
            val calories = Regex("""(\d{3,4})\s*kcal""", RegexOption.IGNORE_CASE)
                .find(strictContent)
                ?.groupValues
                ?.getOrNull(1)
                ?.toIntOrNull()
                ?: 0

            val plan = DietPlan(
                userId = userId,
                title = title,
                duration = duration,
                content = strictContent,
                calories = calories,
                messagesJson = toJson(_messages.value)
            )

            runCatching { dietRepository.savePlan(plan) }
                .onSuccess { _saveStatus.value = "Diet plan saved successfully." }
                .onFailure { _saveStatus.value = "Failed to save plan: ${it.message ?: "unknown error"}" }
        }
    }

    private suspend fun requestAssistantResponse(apiMessages: List<GroqMessage>): String {
        val responseBuilder = StringBuilder()
        dietRepository.sendChatCompletion(apiMessages).collect { chunk ->
            responseBuilder.append(chunk)
        }

        return responseBuilder.toString().trim()
    }

    private fun buildApiMessages(userInput: String): List<GroqMessage> {
        val historyMessages = _messages.value
            .filter { it.content.isNotBlank() }
            .map {
                GroqMessage(
                    role = if (it.isUser) "user" else "assistant",
                    content = it.content
                )
            }

        val intentBoost = if (containsDietIntent(userInput)) {
            listOf(GroqMessage(role = "system", content = STRICT_TEMPLATE_PROMPT))
        } else {
            emptyList()
        }

        return listOf(
            GroqMessage(role = "system", content = SYSTEM_PROMPT)
        ) + intentBoost + historyMessages
    }

    private fun containsDietIntent(userInput: String): Boolean {
        val lower = userInput.lowercase()
        return PLAN_KEYWORDS.any { keyword -> keyword in lower }
    }

    private suspend fun appendTypedAssistantMessage(aiResponse: String) {
        val placeholder = ChatMessage(content = "", isUser = false)
        val withPlaceholder = _messages.value + placeholder
        _messages.value = withPlaceholder
        persistMessages(withPlaceholder)

        val targetIndex = withPlaceholder.lastIndex

        val builder = StringBuilder()
        for (char in aiResponse) {
            delay(15)
            builder.append(char)

            val current = _messages.value
            if (targetIndex < 0 || targetIndex > current.lastIndex) continue

            val updated = current.toMutableList()
            val currentMessage = updated[targetIndex]
            updated[targetIndex] = currentMessage.copy(content = builder.toString())
            val immutable = updated.toList()
            _messages.value = immutable
            persistMessages(immutable)
        }
    }

    private fun appendMessage(message: ChatMessage) {
        val updated = _messages.value + message
        _messages.value = updated
        persistMessages(updated)
    }

    private fun persistMessages(messages: List<ChatMessage>) {
        cachedMessages = messages
    }

    private fun toJson(messages: List<ChatMessage>): String {
        val jsonArray = JSONArray()
        messages.forEach { msg ->
            jsonArray.put(
                JSONObject()
                    .put("content", msg.content)
                    .put("isUser", msg.isUser)
                    .put("timestamp", msg.timestamp)
            )
        }
        return jsonArray.toString()
    }
}
