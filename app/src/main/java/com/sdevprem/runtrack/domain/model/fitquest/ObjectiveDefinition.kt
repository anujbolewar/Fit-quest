package com.sdevprem.runtrack.domain.model.fitquest

data class ObjectiveDefinition(
    val id: String,
    val type: ObjectiveType,
    val target: Double,
    val period: ObjectivePeriod,
    val points: Int,
    val title: String,
    val description: String
)
