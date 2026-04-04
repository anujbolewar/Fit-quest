package com.sdevprem.runtrack.domain.territory

import androidx.compose.ui.graphics.Color

object TerritoryColorResolver {

    fun resolveColor(territory: HexTerritory?): Color = when (territory?.state) {
        null,
        TerritoryState.NEUTRAL -> Color(0x22AAAAAA)
        TerritoryState.CAPTURING -> Color(0xAAF5C518)
        TerritoryState.OWNED -> when {
            territory.controlScore >= 100 -> Color(0xCC1A73E8)
            territory.controlScore >= 60 -> Color(0xCC1557C0)
            else -> Color(0xCC2A8BF5)
        }

        TerritoryState.CONTESTED -> Color(0xCCE8621A)
        TerritoryState.DECAYING -> Color(0x881557C0)
    }

    fun resolveStrokeColor(territory: HexTerritory?): Color = when (territory?.state) {
        TerritoryState.OWNED -> Color(0xFF1A73E8)
        TerritoryState.CAPTURING -> Color(0xFFF5C518)
        TerritoryState.CONTESTED -> Color(0xFFE8621A)
        TerritoryState.DECAYING -> Color(0x881557C0)
        else -> Color(0x33888888)
    }
}
