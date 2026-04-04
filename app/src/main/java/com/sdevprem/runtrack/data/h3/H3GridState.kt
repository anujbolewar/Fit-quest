package com.sdevprem.runtrack.data.h3

import com.google.android.gms.maps.model.LatLng

data class H3GridState(
    val visibleCellIds: Set<String>,
    val capturedCells: Map<String, CapturedCell>,
    val cellBoundaryCache: Map<String, List<LatLng>>,
    val currentDisplayResolution: Int,
    val trackingResolution: Int = 8
)

data class CapturedCell(
    val h3Index: String,
    val capturedAt: Long,
    val visitCount: Int
)
