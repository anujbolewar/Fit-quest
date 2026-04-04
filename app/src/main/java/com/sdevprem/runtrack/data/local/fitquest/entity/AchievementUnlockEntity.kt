package com.sdevprem.runtrack.data.local.fitquest.entity

import androidx.room.Entity

@Entity(
    tableName = "fitquest_achievement_unlock",
    primaryKeys = ["achievementId"]
)
data class AchievementUnlockEntity(
    val achievementId: String,
    val unlockedAt: Long,
    val runId: Long?
)
