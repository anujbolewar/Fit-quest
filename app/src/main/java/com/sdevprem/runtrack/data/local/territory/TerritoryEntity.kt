package com.sdevprem.runtrack.data.local.territory

import androidx.room.Entity

@Entity(tableName = "hex_territory", primaryKeys = ["hexId"])
data class TerritoryEntity(
    val hexId: String,
    val ownerId: String,
    val state: String,
    val controlScore: Int,
    val lastTouchedAt: Long,
    val capturedAt: Long?,
    val updatedAt: Long
)
