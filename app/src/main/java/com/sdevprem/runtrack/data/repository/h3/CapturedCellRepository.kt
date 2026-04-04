package com.sdevprem.runtrack.data.repository.h3

import com.sdevprem.runtrack.data.h3.CapturedCell
import kotlinx.coroutines.flow.Flow

interface CapturedCellRepository {
    fun observeAll(): Flow<List<CapturedCell>>
    suspend fun upsert(cell: CapturedCell)
}
