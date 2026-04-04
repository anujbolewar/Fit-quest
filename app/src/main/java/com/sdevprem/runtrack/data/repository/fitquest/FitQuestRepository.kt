package com.sdevprem.runtrack.data.repository.fitquest

import com.sdevprem.runtrack.domain.model.fitquest.AchievementUnlock
import com.sdevprem.runtrack.domain.model.fitquest.ObjectiveProgress
import kotlinx.coroutines.flow.Flow

interface FitQuestRepository {
    fun observeAllProgress(): Flow<List<ObjectiveProgress>>
    fun observeProgress(objectiveId: String): Flow<ObjectiveProgress?>
    fun observeUnlocks(): Flow<List<AchievementUnlock>>
    suspend fun upsertProgress(progress: ObjectiveProgress)
    suspend fun recordUnlock(unlock: AchievementUnlock)
    suspend fun isUnlocked(achievementId: String): Boolean
}
