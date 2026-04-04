package com.sdevprem.runtrack.domain.h3

import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.uber.h3core.H3Core
import com.uber.h3core.util.LatLng as H3LatLng
import timber.log.Timber
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ViewportGridComputer @Inject constructor() {

    private val h3Core: H3Core? = runCatching { H3Core.newInstance() }
        .onFailure { Timber.e(it, "ViewportGridComputer: failed to initialize H3Core") }
        .getOrNull()

    fun computeVisibleCells(
        bounds: LatLngBounds,
        resolution: Int,
        maxCells: Int = 2500
    ): Set<String> {
        val core = h3Core
        if (core == null) {
            return computeFallbackVisibleCells(bounds, resolution, maxCells)
        }

        val ring = listOf(
            H3LatLng(bounds.southwest.latitude, bounds.southwest.longitude),
            H3LatLng(bounds.southwest.latitude, bounds.northeast.longitude),
            H3LatLng(bounds.northeast.latitude, bounds.northeast.longitude),
            H3LatLng(bounds.northeast.latitude, bounds.southwest.longitude),
            H3LatLng(bounds.southwest.latitude, bounds.southwest.longitude)
        )

        val cells = core.polygonToCellAddresses(ring, emptyList(), resolution)
        if (cells.size > maxCells) return emptySet()
        return cells.toSet()
    }

    fun getCellBoundary(h3Index: String): List<LatLng> {
        if (h3Index.startsWith(FALLBACK_PREFIX)) {
            return fallbackBoundaryForCellId(h3Index)
        }

        val core = h3Core ?: return emptyList()
        return core.cellToBoundary(h3Index).map { LatLng(it.lat, it.lng) }
    }

    fun fallbackCellAddress(lat: Double, lng: Double, resolution: Int): String {
        val size = fallbackCellSizeForResolution(resolution)
        val (q, r) = axialForLatLng(lat, lng, size)
        return fallbackId(resolution, q, r)
    }

    private fun computeFallbackVisibleCells(
        bounds: LatLngBounds,
        resolution: Int,
        maxCells: Int
    ): Set<String> {
        val size = fallbackCellSizeForResolution(resolution)
        val rMin = floor(bounds.southwest.latitude / (1.5 * size)).toInt() - 3
        val rMax = floor(bounds.northeast.latitude / (1.5 * size)).toInt() + 3

        val result = LinkedHashSet<String>()
        for (r in rMin..rMax) {
            val qMin = floor(
                (bounds.southwest.longitude / (SQRT_3 * size)) - (r / 2.0)
            ).toInt() - 3
            val qMax = floor(
                (bounds.northeast.longitude / (SQRT_3 * size)) - (r / 2.0)
            ).toInt() + 3

            for (q in qMin..qMax) {
                val center = centerForAxial(q, r, size)
                if (!inExpandedBounds(center, bounds, size * 1.5)) continue

                result.add(fallbackId(resolution, q, r))
                if (result.size > maxCells) {
                    return emptySet()
                }
            }
        }
        return result
    }

    private fun fallbackBoundaryForCellId(cellId: String): List<LatLng> {
        val tokens = cellId.split("_")
        if (tokens.size < 4) return emptyList()

        val resolution = tokens[1].toIntOrNull() ?: return emptyList()
        val q = tokens[2].toIntOrNull() ?: return emptyList()
        val r = tokens[3].toIntOrNull() ?: return emptyList()

        val size = fallbackCellSizeForResolution(resolution)
        val center = centerForAxial(q, r, size)

        return (0 until 6).map { i ->
            val angle = (60.0 * i - 30.0) * (PI / 180.0)
            LatLng(
                center.latitude + size * sin(angle),
                center.longitude + size * cos(angle)
            )
        }
    }

    private fun centerForAxial(q: Int, r: Int, size: Double): LatLng {
        val lng = SQRT_3 * size * (q + (r / 2.0))
        val lat = 1.5 * size * r
        return LatLng(lat, lng)
    }

    private fun axialForLatLng(lat: Double, lng: Double, size: Double): Pair<Int, Int> {
        val r = (lat / (1.5 * size)).roundToInt()
        val q = ((lng / (SQRT_3 * size)) - (r / 2.0)).roundToInt()
        return q to r
    }

    private fun inExpandedBounds(point: LatLng, bounds: LatLngBounds, pad: Double): Boolean {
        return point.latitude in (bounds.southwest.latitude - pad)..(bounds.northeast.latitude + pad) &&
            point.longitude in (bounds.southwest.longitude - pad)..(bounds.northeast.longitude + pad)
    }

    private fun fallbackCellSizeForResolution(resolution: Int): Double {
        return when {
            resolution <= 6 -> 0.006
            resolution == 7 -> 0.003
            resolution == 8 -> 0.0015
            resolution == 9 -> 0.00075
            else -> 0.00038
        }
    }

    private fun fallbackId(resolution: Int, q: Int, r: Int): String {
        return "${FALLBACK_PREFIX}_${resolution}_${q}_${r}"
    }

    companion object {
        private const val FALLBACK_PREFIX = "fallback"
        private val SQRT_3 = sqrt(3.0)
    }
}
