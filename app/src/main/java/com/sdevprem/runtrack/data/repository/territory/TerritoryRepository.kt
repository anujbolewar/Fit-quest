package com.sdevprem.runtrack.data.repository.territory

import com.sdevprem.runtrack.domain.territory.HexTerritory
import kotlinx.coroutines.flow.Flow

interface TerritoryRepository {
    fun observeVisibleTerritories(cellIds: Set<String>): Flow<List<HexTerritory>>
    fun observeTerritory(hexId: String): Flow<HexTerritory?>
    fun observeAllOwned(): Flow<List<HexTerritory>>
    suspend fun upsertTerritory(territory: HexTerritory)
    suspend fun bulkUpsert(territories: List<HexTerritory>)
    suspend fun getAllDecaying(): List<HexTerritory>
}
