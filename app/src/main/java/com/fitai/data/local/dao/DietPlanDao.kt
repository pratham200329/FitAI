// FILE: app/src/main/java/com/fitai/data/local/dao/DietPlanDao.kt
package com.fitai.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.fitai.data.local.entity.DietPlanEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DietPlanDao {
    @Query("SELECT * FROM diet_plans WHERE userId = :userId ORDER BY createdAt DESC")
    fun getDietPlansByUserId(userId: Long): Flow<List<DietPlanEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDietPlan(dietPlan: DietPlanEntity): Long

    @Query("DELETE FROM diet_plans WHERE id = :planId")
    suspend fun deleteDietPlanById(planId: Long)

    @Delete
    suspend fun deleteDietPlan(dietPlan: DietPlanEntity)
}
