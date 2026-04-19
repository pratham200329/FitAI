// FILE: app/src/main/java/com/fitai/ui/screen/auth/AuthViewModel.kt
package com.fitai.ui.screen.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fitai.data.local.entity.UserEntity
import com.fitai.data.repository.AuthRepository
import com.fitai.util.PasswordHasher
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed class AuthState {
    object Idle : AuthState()
    object Loading : AuthState()
    data class Success(val userId: Long) : AuthState()
    data class Error(val message: String) : AuthState()
}

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _authState = MutableStateFlow<AuthState>(AuthState.Idle)
    val authState: StateFlow<AuthState> = _authState

    fun login(email: String, pass: String) {
        viewModelScope.launch {
            _authState.value = AuthState.Loading
            val result = authRepository.login(email, pass)
            result.onSuccess {
                _authState.value = AuthState.Success(it)
            }.onFailure {
                _authState.value = AuthState.Error(it.message ?: "Login failed")
            }
        }
    }

    fun register(
        name: String,
        email: String,
        pass: String,
        age: String,
        weight: String,
        height: String,
        goal: String
    ) {
        viewModelScope.launch {
            _authState.value = AuthState.Loading
            val user = UserEntity(
                name = name,
                email = email,
                passwordHash = PasswordHasher.hash(pass),
                age = age.toIntOrNull() ?: 0,
                weightKg = weight.toDoubleOrNull() ?: 0.0,
                heightCm = height.toDoubleOrNull() ?: 0.0,
                goal = goal
            )
            val result = authRepository.register(user)
            result.onSuccess {
                _authState.value = AuthState.Success(it)
                authRepository.persistUserId(it)
            }.onFailure {
                _authState.value = AuthState.Error(it.message ?: "Registration failed")
            }
        }
    }
}
