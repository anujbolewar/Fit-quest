package com.sdevprem.runtrack.domain.territory

sealed class TerritoryEvent {
    data class CaptureBegan(val hexId: String) : TerritoryEvent()
    data class CaptureCompleted(val hexId: String, val territory: HexTerritory) : TerritoryEvent()
    data class DecayBegan(val hexId: String) : TerritoryEvent()
    data class ScoreUpdated(val hexId: String, val newScore: Int) : TerritoryEvent()
}
