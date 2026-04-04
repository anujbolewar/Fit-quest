package com.sdevprem.runtrack.domain.territory

data class HexTerritory(
    val hexId: String,
    val ownerId: String = "local_player",
    val state: TerritoryState,
    val controlScore: Int,
    val lastTouchedAt: Long,
    val capturedAt: Long?,
    val updatedAt: Long
) {
    val isOwned: Boolean
        get() = state == TerritoryState.OWNED

    val isActive: Boolean
        get() = state == TerritoryState.CAPTURING || state == TerritoryState.OWNED
}
