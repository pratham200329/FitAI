package com.fitai.ui.screen.dashboard

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fitai.data.repository.AuthRepository
import com.fitai.data.repository.FitnessRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.max

data class DashboardState(
    val isLoading: Boolean = false,
    val hasPermission: Boolean = false,
    val steps: Int = 0,
    val calories: Double = 0.0,
    val distance: Double = 0.0,
    val error: String? = null
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val repository: FitnessRepository,
    private val authRepository: AuthRepository
) : ViewModel() {

    companion object {
        private const val TAG = "FitAI-Health"
    }

    private val _uiState = MutableStateFlow(DashboardState())
    val uiState: StateFlow<DashboardState> = _uiState.asStateFlow()

    private val _hasPermission = MutableStateFlow(false)
    val hasPermission: StateFlow<Boolean> = _hasPermission.asStateFlow()

    val requiredPermissions: Set<String> = repository.permissions

    init {
        observeLiveSteps()
        refreshPermissionState()
        if (!repository.needsActivityRecognitionPermission()) {
            repository.startStepTracking()
        }
    }

    fun needsActivityRecognitionPermission(): Boolean {
        return repository.needsActivityRecognitionPermission()
    }

    fun onActivityRecognitionPermissionResult(granted: Boolean) {
        if (granted) {
            repository.startStepTracking()
        }
    }

    fun startStepTracking() {
        repository.startStepTracking()
    }

    suspend fun buildDietPromptForCurrentUser(): String {
        val fallback = "Generate a personalized 7-day diet plan for me based on my profile goal."
        val userId = authRepository.getLoggedInUserId().first()
        if (userId == -1L) return fallback

        val user = authRepository.getUserByIdSync(userId) ?: return fallback
        return """
            Generate a personalized 7-day diet plan for me.
            Goal: ${user.goal}
            Age: ${user.age}
            Weight: ${user.weightKg} kg
            Height: ${user.heightCm} cm
            Include calories per meal and simple Indian food options.
        """.trimIndent()
    }

    private fun observeLiveSteps() {
        viewModelScope.launch {
            repository.stepsFlow.collect { sensorSteps ->
                _uiState.update { current ->
                    val merged = max(current.steps, sensorSteps)
                    if (merged == current.steps) current else current.copy(steps = merged)
                }
            }
        }
    }

    fun onPermissionResult(grantedPermissions: Set<String>) {
        viewModelScope.launch {
            val callbackGranted = grantedPermissions.containsAll(requiredPermissions)
            _hasPermission.value = if (callbackGranted) true else repository.hasPermissions()
            Log.d(
                TAG,
                "onPermissionResult callbackGranted=$callbackGranted grantedPermissions=$grantedPermissions finalHasPermission=${_hasPermission.value}"
            )
            _uiState.update {
                it.copy(
                    hasPermission = _hasPermission.value,
                    error = if (_hasPermission.value) null else "Health Data Access required"
                )
            }

            if (_hasPermission.value) {
                loadFitnessData()
            }
        }
    }

    fun refreshPermissionState() {
        viewModelScope.launch {
            _hasPermission.value = repository.hasPermissions()
            Log.d(TAG, "refreshPermissionState hasPermission=${_hasPermission.value}")
            _uiState.update {
                it.copy(
                    hasPermission = _hasPermission.value,
                    error = if (_hasPermission.value) null else "Health Data Access required"
                )
            }
            loadFitnessData()
        }
    }

    fun loadFitnessData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }

            val steps = repository.getTodaySteps()
            val calories = if (_hasPermission.value) repository.getTodayCaloriesValue() else 0.0
            val distance = if (_hasPermission.value) repository.getDistance() else 0.0
            Log.d(TAG, "loadFitnessData steps=$steps calories=$calories distance=$distance")

            _uiState.update { current ->
                current.copy(
                    isLoading = false,
                    hasPermission = _hasPermission.value,
                    steps = max(current.steps, steps),
                    calories = calories,
                    distance = distance,
                    error = if (_hasPermission.value) {
                        null
                    } else {
                        "Health Data Access required for calories and distance"
                    }
                )
            }
        }
    }

    override fun onCleared() {
        repository.stopStepTracking()
        super.onCleared()
    }
}
