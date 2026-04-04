package com.sdevprem.runtrack.domain.territory

import com.uber.h3core.H3Core
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AdjacencyChecker @Inject constructor() {

    private val h3Core: H3Core? = runCatching { H3Core.newInstance() }
        .onFailure { Timber.e(it, "AdjacencyChecker: failed to initialize H3Core") }
        .getOrNull()

    fun canCapture(hexId: String, ownedHexIds: Set<String>): Boolean {
        if (ownedHexIds.isEmpty()) return true

        if (hexId.startsWith(FALLBACK_PREFIX)) {
            return fallbackAdjacent(hexId, ownedHexIds)
        }

        val core = h3Core ?: return true
        val neighbors = runCatching { core.gridDisk(hexId, 1).toSet() }
            .onFailure { Timber.e(it, "AdjacencyChecker: gridDisk failed for $hexId") }
            .getOrDefault(emptySet())

        return neighbors.any { it in ownedHexIds }
    }

    private fun fallbackAdjacent(hexId: String, ownedHexIds: Set<String>): Boolean {
        val parts = hexId.split("_")
        if (parts.size < 4) return true

        val res = parts[1]
        val q = parts[2].toIntOrNull() ?: return true
        val r = parts[3].toIntOrNull() ?: return true

        val deltas = listOf(
            0 to 0,
            1 to 0,
            -1 to 0,
            0 to 1,
            0 to -1,
            1 to -1,
            -1 to 1
        )

        return deltas.any { (dq, dr) ->
            "${FALLBACK_PREFIX}_${res}_${q + dq}_${r + dr}" in ownedHexIds
        }
    }

    companion object {
        private const val FALLBACK_PREFIX = "fallback"
    }
}
