package com.sdevprem.runtrack.data.local.fitquest.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "fitquest_objective_progress")
data class ObjectiveProgressEntity(
    @PrimaryKey
    val objectiveId: String,
    val current: Double,
    val target: Double,
    val lastUpdated: Long,
    val completedAt: Long?
)
