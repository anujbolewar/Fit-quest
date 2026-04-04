package com.sdevprem.runtrack.domain.model.fitquest

data class ObjectiveProgress(
    val objectiveId: String,
    val current: Double,
    val target: Double,
    val lastUpdated: Long,
    val completedAt: Long?
) {
    val percentage: Float
        get() = (current / target).coerceIn(0.0, 1.0).toFloat()

    val isComplete: Boolean
        get() = completedAt != null
}
