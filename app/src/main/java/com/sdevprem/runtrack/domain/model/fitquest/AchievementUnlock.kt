package com.sdevprem.runtrack.domain.model.fitquest

data class AchievementUnlock(
    val achievementId: String,
    val unlockedAt: Long,
    val runId: Long?
)
