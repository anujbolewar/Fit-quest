package com.sdevprem.runtrack.data.repository.h3

import com.sdevprem.runtrack.data.h3.CapturedCell
import com.sdevprem.runtrack.data.local.h3.CapturedCellDao
import com.sdevprem.runtrack.data.local.h3.CapturedCellEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DefaultCapturedCellRepository @Inject constructor(
    private val capturedCellDao: CapturedCellDao
) : CapturedCellRepository {

    override fun observeAll(): Flow<List<CapturedCell>> {
        return capturedCellDao.observeAll().map { entities ->
            entities.map(::toDomain)
        }
    }

    override suspend fun upsert(cell: CapturedCell) {
        capturedCellDao.upsert(toEntity(cell))
    }

    private fun toDomain(entity: CapturedCellEntity): CapturedCell {
        return CapturedCell(
            h3Index = entity.h3Index,
            capturedAt = entity.capturedAt,
            visitCount = entity.visitCount
        )
    }

    private fun toEntity(domain: CapturedCell): CapturedCellEntity {
        return CapturedCellEntity(
            h3Index = domain.h3Index,
            capturedAt = domain.capturedAt,
            visitCount = domain.visitCount,
            resolution = DEFAULT_TRACKING_RESOLUTION
        )
    }

    companion object {
        private const val DEFAULT_TRACKING_RESOLUTION = 8
    }
}
