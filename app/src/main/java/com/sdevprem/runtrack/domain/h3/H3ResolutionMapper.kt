package com.sdevprem.runtrack.domain.h3

import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class H3ResolutionMapper @Inject constructor() {

    private var lastResolutionChangeZoom: Float? = null
    private var lastResolution: Int? = null
    private var lastResolutionChangeAtMs: Long = 0L

    @Synchronized
    fun getDisplayResolution(zoom: Float): Int {
        val candidate = baseResolutionFor(zoom)
        val previous = lastResolution
        if (previous == null) {
            lastResolution = candidate
            lastResolutionChangeZoom = zoom
            lastResolutionChangeAtMs = System.currentTimeMillis()
            return candidate
        }

        if (candidate == previous) return previous

        val lastZoom = lastResolutionChangeZoom ?: zoom
        if (kotlin.math.abs(zoom - lastZoom) <= HYSTERESIS_ZOOM_DELTA) {
            return previous
        }

        val now = System.currentTimeMillis()
        if (now - lastResolutionChangeAtMs < MIN_CHANGE_INTERVAL_MS) {
            return previous
        }

        lastResolution = candidate
        lastResolutionChangeZoom = zoom
        lastResolutionChangeAtMs = now
        return candidate
    }

    private fun baseResolutionFor(zoom: Float): Int = when {
        zoom < 12f -> 7
        zoom < 14f -> 8
        zoom < 16f -> 9
        else -> 10
    }

    companion object {
        private const val HYSTERESIS_ZOOM_DELTA = 0.4f
        private const val MIN_CHANGE_INTERVAL_MS = 300L
    }
}
