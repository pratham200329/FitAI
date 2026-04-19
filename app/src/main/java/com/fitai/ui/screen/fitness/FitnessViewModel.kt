// FILE: app/src/main/java/com/fitai/ui/screen/fitness/FitnessViewModel.kt
package com.fitai.ui.screen.fitness

import android.util.Log
import androidx.health.connect.client.HealthConnectClient
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fitai.data.repository.FitnessRepository
import com.fitai.domain.model.FitnessData
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class FitnessUiState(
    val isLoading: Boolean = false,
    val fitnessData: FitnessData = FitnessData(),
    val hasPermissions: Boolean = false,
    val isHealthConnectAvailable: Boolean = true,
    val isProviderUpdateRequired: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class FitnessViewModel @Inject constructor(
    private val fitnessRepository: FitnessRepository
) : ViewModel() {

    companion object {
        private const val TAG = "FitAI-Health"
    }

    private val _uiState = MutableStateFlow(FitnessUiState())
    val uiState: StateFlow<FitnessUiState> = _uiState

    val requiredPermissions = fitnessRepository.permissions

    init {
        Log.d(TAG, "init requiredPermissions=$requiredPermissions")
        checkPermissionsAndLoadData()
    }

    fun onPermissionsResult(grantedPermissions: Set<String>) {
        Log.d(TAG, "onPermissionsResult granted=$grantedPermissions required=$requiredPermissions")
        val grantedAll = requiredPermissions.all { permission -> permission in grantedPermissions }
        if (grantedAll) {
            _uiState.value = _uiState.value.copy(
                hasPermissions = true,
                error = null,
                isHealthConnectAvailable = true
            )
            Log.d(TAG, "onPermissionsResult all-granted via callback")
            loadFitnessData()
            return
        }

        viewModelScope.launch {
            val hasPermsNow = fitnessRepository.hasAllPermissions()
            Log.d(TAG, "onPermissionsResult fallback hasAllPermissions=$hasPermsNow")
            if (hasPermsNow) {
                _uiState.value = _uiState.value.copy(
                    hasPermissions = true,
                    error = null,
                    isHealthConnectAvailable = true
                )
                loadFitnessData()
            } else {
                _uiState.value = _uiState.value.copy(
                    hasPermissions = false,
                    error = "Permissions not granted. Tap Open Health Connect Settings and enable access."
                )
            }
        }
    }

    fun checkPermissionsAndLoadData() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)

            val sdkStatus = fitnessRepository.getSdkStatus()
            val providerUpdateRequired =
                sdkStatus == HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED
            Log.d(TAG, "checkPermissions sdkStatus=$sdkStatus providerUpdateRequired=$providerUpdateRequired")

            val available = fitnessRepository.isHealthConnectAvailable()
            Log.d(TAG, "checkPermissions available=$available")
            if (!available) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    isHealthConnectAvailable = false,
                    isProviderUpdateRequired = providerUpdateRequired,
                    hasPermissions = false,
                    error = if (providerUpdateRequired) {
                        "Health Connect needs an update"
                    } else {
                        "Health Connect is not available"
                    }
                )
                return@launch
            }

            val hasPerms = fitnessRepository.hasAllPermissions()
            Log.d(TAG, "checkPermissions hasAllPermissions=$hasPerms")
            _uiState.value = _uiState.value.copy(
                hasPermissions = hasPerms,
                isHealthConnectAvailable = true,
                isProviderUpdateRequired = false
            )

            if (hasPerms) {
                loadFitnessData()
            } else {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = "Grant Health Connect permissions to sync data"
                )
            }
        }
    }

    fun loadFitnessData() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            val result = fitnessRepository.getTodayFitnessData()
            Log.d(TAG, "loadFitnessData success=${result.isSuccess} data=${result.getOrNull()}")
            _uiState.value = _uiState.value.copy(
                isLoading = false,
                fitnessData = result.getOrDefault(FitnessData()),
                error = if (result.isFailure) "Failed to load fitness data" else null
            )
        }
    }
}
