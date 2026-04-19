// FILE: app/src/main/java/com/fitai/ui/screen/profile/ProfileViewModel.kt
package com.fitai.ui.screen.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fitai.data.local.entity.UserEntity



import com.fitai.data.repository.AuthRepository
import com.fitai.data.repository.DietRepository
import com.fitai.domain.model.DietPlan
import com.fitai.domain.model.User
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileUiState(
    val user: User? = null,
    val savedPlans: List<DietPlan> = emptyList(),
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val statusMessage: String? = null
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val dietRepository: DietRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState
    private var currentUserEntity: UserEntity? = null

    init {
        loadProfileData()
    }

    private fun loadProfileData() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            val userId = authRepository.getLoggedInUserId().first()
            if (userId != -1L) {
                val entity = authRepository.getUserByIdSync(userId)
                currentUserEntity = entity
                val user = entity?.let { User(it.id, it.name, it.email, it.age, it.weightKg, it.heightCm, it.goal) }
                
                dietRepository.getSavedPlans(userId).collect { plans ->
                    _uiState.value = _uiState.value.copy(
                        user = user,
                        savedPlans = plans,
                        isLoading = false,
                        statusMessage = null
                    )
                }
            }
        }
    }

    fun updateProfile(
        name: String,
        age: String,
        weightKg: String,
        heightCm: String,
        goal: String
    ) {
        val baseline = currentUserEntity ?: return
        val parsedAge = age.toIntOrNull()
        val parsedWeight = weightKg.toDoubleOrNull()
        val parsedHeight = heightCm.toDoubleOrNull()

        if (name.isBlank() || goal.isBlank() || parsedAge == null || parsedWeight == null || parsedHeight == null) {
            _uiState.value = _uiState.value.copy(statusMessage = "Please enter valid profile details")
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSaving = true, statusMessage = null)
            val updatedEntity = baseline.copy(
                name = name.trim(),
                age = parsedAge,
                weightKg = parsedWeight,
                heightCm = parsedHeight,
                goal = goal.trim()
            )
            runCatching { authRepository.updateUser(updatedEntity) }
                .onSuccess {
                    currentUserEntity = updatedEntity
                    _uiState.value = _uiState.value.copy(
                        isSaving = false,
                        user = User(
                            id = updatedEntity.id,
                            name = updatedEntity.name,
                            email = updatedEntity.email,
                            age = updatedEntity.age,
                            weightKg = updatedEntity.weightKg,
                            heightCm = updatedEntity.heightCm,
                            goal = updatedEntity.goal
                        ),
                        statusMessage = "Profile updated"
                    )
                }
                .onFailure {
                    _uiState.value = _uiState.value.copy(
                        isSaving = false,
                        statusMessage = "Failed to update profile"
                    )
                }
        }
    }

    fun clearStatusMessage() {
        _uiState.value = _uiState.value.copy(statusMessage = null)
    }

    fun logout() {
        viewModelScope.launch {
            authRepository.logout()
        }
    }

    fun deletePlan(planId: Long) {
        viewModelScope.launch {
            dietRepository.deletePlan(planId)
        }
    }
}
