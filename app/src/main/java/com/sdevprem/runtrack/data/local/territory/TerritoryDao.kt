package com.sdevprem.runtrack.data.local.territory

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface TerritoryDao {

    @Query("SELECT * FROM hex_territory WHERE hexId IN (:cellIds)")
    fun observeVisibleTerritories(cellIds: Set<String>): Flow<List<TerritoryEntity>>

    @Query("SELECT * FROM hex_territory WHERE hexId = :hexId")
    fun observeTerritory(hexId: String): Flow<TerritoryEntity?>

    @Upsert
    suspend fun upsertTerritory(entity: TerritoryEntity)

    @Transaction
    suspend fun bulkUpsert(entities: List<TerritoryEntity>) {
        entities.forEach { upsertTerritory(it) }
    }

    @Query("SELECT * FROM hex_territory WHERE state = 'DECAYING'")
    suspend fun getAllDecaying(): List<TerritoryEntity>

    @Query("SELECT * FROM hex_territory WHERE state = 'OWNED'")
    fun observeAllOwned(): Flow<List<TerritoryEntity>>
}
