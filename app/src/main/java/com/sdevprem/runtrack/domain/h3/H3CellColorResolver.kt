package com.sdevprem.runtrack.domain.h3

import androidx.compose.ui.graphics.Color
import com.sdevprem.runtrack.data.h3.CapturedCell
import com.sdevprem.runtrack.data.h3.H3GridState
import com.uber.h3core.H3Core
import timber.log.Timber

object H3CellColorResolver {

    private val h3Core: H3Core? by lazy {
        runCatching { H3Core.newInstance() }
            .onFailure { Timber.e(it, "H3CellColorResolver: failed to initialize H3Core") }
            .getOrNull()
    }

    fun resolveColor(cell: CapturedCell?): Color = when {
        cell == null -> Color(0x16CFCFCF)
        cell.visitCount == 1 -> Color(0xBB1A73E8)
        cell.visitCount <= 3 -> Color(0xBB1557C0)
        else -> Color(0xBB0D3B8E)
    }

    fun resolveCapturedAtDisplayResolution(
        displayCellId: String,
        state: H3GridState
    ): CapturedCell? {
        if (displayCellId.startsWith("fallback_")) {
            return state.capturedCells[displayCellId]
        }

        val trackingRes = state.trackingResolution
        val displayRes = state.currentDisplayResolution

        if (displayRes == trackingRes) {
            return state.capturedCells[displayCellId]
        }

        val core = h3Core ?: return state.capturedCells[displayCellId]

        if (displayRes < trackingRes) {
            val children = runCatching { core.cellToChildren(displayCellId, trackingRes) }
                .getOrElse { return null }
            val matchingChildren = children.mapNotNull { state.capturedCells[it] }
            if (matchingChildren.isEmpty()) return null

            val earliestCapture = matchingChildren.minOf { it.capturedAt }
            val visits = matchingChildren.sumOf { it.visitCount }
            return CapturedCell(
                h3Index = displayCellId,
                capturedAt = earliestCapture,
                visitCount = visits
            )
        }

        return runCatching {
            val parent = core.cellToParentAddress(displayCellId, trackingRes)
            state.capturedCells[parent]
        }.getOrNull()
    }
}
