// FILE: app/src/main/java/com/fitai/data/repository/AuthRepository.kt
package com.fitai.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import com.fitai.data.local.dao.UserDao
import com.fitai.data.local.entity.UserEntity
import com.fitai.util.PasswordHasher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepository @Inject constructor(
    private val userDao: UserDao,
    private val dataStore: DataStore<Preferences>
) {
    private val USER_ID_KEY = longPreferencesKey("logged_in_user_id")

    suspend fun register(user: UserEntity): Result<Long> {
        return try {
            val existing = userDao.getUserByEmail(user.email)
            if (existing != null) return Result.failure(Exception("Email already registered"))
            val id = userDao.insertUser(user)
            Result.success(id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun login(email: String, password: String): Result<Long> {
        return try {
            val user = userDao.getUserByEmail(email) ?: return Result.failure(Exception("User not found"))
            if (user.passwordHash == PasswordHasher.hash(password)) {
                persistUserId(user.id)
                Result.success(user.id)
            } else {
                Result.failure(Exception("Invalid password"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun persistUserId(userId: Long) {
        dataStore.edit { it[USER_ID_KEY] = userId }
    }

    fun getLoggedInUserId(): Flow<Long> {
        return dataStore.data.map { it[USER_ID_KEY] ?: -1L }
    }

    suspend fun logout() {
        dataStore.edit { it.remove(USER_ID_KEY) }
    }

    fun getUserById(id: Long) = userDao.getUserById(id)
    
    suspend fun getUserByIdSync(id: Long) = userDao.getUserByIdSync(id)
    
    suspend fun updateUser(user: UserEntity) = userDao.updateUser(user)
}
