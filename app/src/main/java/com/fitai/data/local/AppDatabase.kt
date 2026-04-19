// FILE: app/src/main/java/com/fitai/data/local/AppDatabase.kt
package com.fitai.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.fitai.data.local.dao.DietPlanDao
import com.fitai.data.local.dao.UserDao
import com.fitai.data.local.entity.DietPlanEntity
import com.fitai.data.local.entity.UserEntity

@Database(entities = [UserEntity::class, DietPlanEntity::class], version = 2, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun dietPlanDao(): DietPlanDao
}
