package com.sdevprem.runtrack.data.repository.territory

import com.sdevprem.runtrack.data.local.territory.TerritoryDao
import com.sdevprem.runtrack.data.local.territory.TerritoryEntity
import com.sdevprem.runtrack.domain.territory.HexTerritory
import com.sdevprem.runtrack.domain.territory.TerritoryState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DefaultTerritoryRepository @Inject constructor(
    private val territoryDao: TerritoryDao
) : TerritoryRepository {

    override fun observeVisibleTerritories(cellIds: Set<String>): Flow<List<HexTerritory>> {
        return territoryDao.observeVisibleTerritories(cellIds).map { entities ->
            entities.map(::toDomain)
        }
    }

    override fun observeTerritory(hexId: String): Flow<HexTerritory?> {
        return territoryDao.observeTerritory(hexId).map { entity ->
            entity?.let(::toDomain)
        }
    }

    override fun observeAllOwned(): Flow<List<HexTerritory>> {
        return territoryDao.observeAllOwned().map { entities ->
            entities.map(::toDomain)
        }
    }

    override suspend fun upsertTerritory(territory: HexTerritory) {
        territoryDao.upsertTerritory(toEntity(territory))
    }

    override suspend fun bulkUpsert(territories: List<HexTerritory>) {
        territoryDao.bulkUpsert(territories.map(::toEntity))
    }

    override suspend fun getAllDecaying(): List<HexTerritory> {
        return territoryDao.getAllDecaying().map(::toDomain)
    }

    private fun toEntity(domain: HexTerritory): TerritoryEntity {
        return TerritoryEntity(
            hexId = domain.hexId,
            ownerId = domain.ownerId,
            state = domain.state.name,
            controlScore = domain.controlScore,
            lastTouchedAt = domain.lastTouchedAt,
            capturedAt = domain.capturedAt,
            updatedAt = domain.updatedAt
        )
    }

    private fun toDomain(entity: TerritoryEntity): HexTerritory {
        val parsedState = runCatching { TerritoryState.valueOf(entity.state) }
            .getOrDefault(TerritoryState.NEUTRAL)

        return HexTerritory(
            hexId = entity.hexId,
            ownerId = entity.ownerId,
            state = parsedState,
            controlScore = entity.controlScore,
            lastTouchedAt = entity.lastTouchedAt,
            capturedAt = entity.capturedAt,
            updatedAt = entity.updatedAt
        )
    }
}
