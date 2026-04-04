package com.sdevprem.runtrack.data.repository.fitquest

import com.sdevprem.runtrack.data.local.fitquest.dao.AchievementUnlockDao
import com.sdevprem.runtrack.data.local.fitquest.dao.ObjectiveProgressDao
import com.sdevprem.runtrack.data.local.fitquest.entity.AchievementUnlockEntity
import com.sdevprem.runtrack.data.local.fitquest.entity.ObjectiveProgressEntity
import com.sdevprem.runtrack.domain.model.fitquest.AchievementUnlock
import com.sdevprem.runtrack.domain.model.fitquest.ObjectiveProgress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DefaultFitQuestRepository @Inject constructor(
    private val objectiveProgressDao: ObjectiveProgressDao,
    private val achievementUnlockDao: AchievementUnlockDao
) : FitQuestRepository {

    override fun observeAllProgress(): Flow<List<ObjectiveProgress>> {
        return objectiveProgressDao.getAllProgress().map { list ->
            list.map(::toDomain)
        }
    }

    override fun observeProgress(objectiveId: String): Flow<ObjectiveProgress?> {
        return objectiveProgressDao.getProgressForObjective(objectiveId).map { entity ->
            entity?.let(::toDomain)
        }
    }

    override fun observeUnlocks(): Flow<List<AchievementUnlock>> {
        return achievementUnlockDao.getAllUnlocks().map { list ->
            list.map(::toDomain)
        }
    }

    override suspend fun upsertProgress(progress: ObjectiveProgress) {
        objectiveProgressDao.upsertProgress(toEntity(progress))
    }

    override suspend fun recordUnlock(unlock: AchievementUnlock) {
        achievementUnlockDao.insert(toEntity(unlock))
    }

    override suspend fun isUnlocked(achievementId: String): Boolean {
        return achievementUnlockDao.isUnlocked(achievementId).first()
    }

    private fun toDomain(entity: ObjectiveProgressEntity): ObjectiveProgress {
        return ObjectiveProgress(
            objectiveId = entity.objectiveId,
            current = entity.current,
            target = entity.target,
            lastUpdated = entity.lastUpdated,
            completedAt = entity.completedAt
        )
    }

    private fun toDomain(entity: AchievementUnlockEntity): AchievementUnlock {
        return AchievementUnlock(
            achievementId = entity.achievementId,
            unlockedAt = entity.unlockedAt,
            runId = entity.runId
        )
    }

    private fun toEntity(domain: ObjectiveProgress): ObjectiveProgressEntity {
        return ObjectiveProgressEntity(
            objectiveId = domain.objectiveId,
            current = domain.current,
            target = domain.target,
            lastUpdated = domain.lastUpdated,
            completedAt = domain.completedAt
        )
    }

    private fun toEntity(domain: AchievementUnlock): AchievementUnlockEntity {
        return AchievementUnlockEntity(
            achievementId = domain.achievementId,
            unlockedAt = domain.unlockedAt,
            runId = domain.runId
        )
    }
}
