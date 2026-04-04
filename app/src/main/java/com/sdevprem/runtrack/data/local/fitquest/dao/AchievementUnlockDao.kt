package com.sdevprem.runtrack.data.local.fitquest.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.sdevprem.runtrack.data.local.fitquest.entity.AchievementUnlockEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AchievementUnlockDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: AchievementUnlockEntity)

    @Query("SELECT * FROM fitquest_achievement_unlock")
    fun getAllUnlocks(): Flow<List<AchievementUnlockEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM fitquest_achievement_unlock WHERE achievementId = :achievementId)")
    fun isUnlocked(achievementId: String): Flow<Boolean>
}
