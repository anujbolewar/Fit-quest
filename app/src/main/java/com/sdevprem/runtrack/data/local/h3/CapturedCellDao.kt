package com.sdevprem.runtrack.data.local.h3

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CapturedCellDao {

    @Upsert
    suspend fun upsert(entity: CapturedCellEntity)

    @Query("SELECT * FROM captured_cells")
    fun observeAll(): Flow<List<CapturedCellEntity>>

    @Query("SELECT * FROM captured_cells WHERE h3Index = :index")
    fun observe(index: String): Flow<CapturedCellEntity?>
}
