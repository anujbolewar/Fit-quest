package com.sdevprem.runtrack.data.local.h3

import androidx.room.Entity

@Entity(tableName = "captured_cells", primaryKeys = ["h3Index"])
data class CapturedCellEntity(
    val h3Index: String,
    val capturedAt: Long,
    val visitCount: Int,
    val resolution: Int
)
