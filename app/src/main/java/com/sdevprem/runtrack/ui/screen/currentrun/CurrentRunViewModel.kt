package com.sdevprem.runtrack.ui.screen.currentrun

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.maps.model.LatLngBounds
import com.sdevprem.runtrack.BuildConfig
import com.sdevprem.runtrack.data.demo.DemoDataProvider
import com.sdevprem.runtrack.data.h3.CapturedCell
import com.sdevprem.runtrack.data.h3.H3GridState
import com.sdevprem.runtrack.data.model.Run
import com.sdevprem.runtrack.data.repository.AppRepository
import com.sdevprem.runtrack.data.repository.H3Repository
import com.sdevprem.runtrack.data.repository.h3.CapturedCellRepository
import com.sdevprem.runtrack.data.repository.territory.TerritoryRepository
import com.sdevprem.runtrack.data.tracking.sensor.StepCounterSensor
import com.sdevprem.runtrack.di.ApplicationScope
import com.sdevprem.runtrack.di.IoDispatcher
import com.sdevprem.runtrack.domain.h3.H3ResolutionMapper
import com.sdevprem.runtrack.domain.h3.ViewportGridComputer
import com.sdevprem.runtrack.domain.territory.TerritoryEngine
import com.sdevprem.runtrack.domain.demo.DemoModeManager
import com.sdevprem.runtrack.domain.model.CurrentRunStateWithCalories
import com.sdevprem.runtrack.domain.tracking.TrackingManager
import com.sdevprem.runtrack.domain.tracking.model.lastLocationPoint
import com.sdevprem.runtrack.domain.usecase.GetCurrentRunStateWithCaloriesUseCase
import com.uber.h3core.H3Core
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import java.math.RoundingMode
import java.util.Date
import javax.inject.Inject

@HiltViewModel
class CurrentRunViewModel @Inject constructor(
    private val trackingManager: TrackingManager,
    private val repository: AppRepository,
    @ApplicationScope private val appCoroutineScope: CoroutineScope,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    getCurrentRunStateWithCaloriesUseCase: GetCurrentRunStateWithCaloriesUseCase,
    private val h3Repository: H3Repository,
    private val capturedCellRepository: CapturedCellRepository,
    private val territoryRepository: TerritoryRepository,
    private val stepCounterSensor: StepCounterSensor,
    private val demoModeManager: DemoModeManager,
    private val demoDataProvider: DemoDataProvider,
    private val territoryEngine: TerritoryEngine
) : ViewModel() {

    private val h3Core: H3Core? = runCatching { H3Core.newInstance() }
        .onFailure { Timber.e(it, "CurrentRunViewModel: failed to initialize H3Core for capture mapping") }
        .getOrNull()
    private val resolutionMapper = H3ResolutionMapper()
    private val viewportGridComputer = ViewportGridComputer()

    private val _gridState = MutableStateFlow(
        H3GridState(
            visibleCellIds = emptySet(),
            capturedCells = emptyMap(),
            cellBoundaryCache = emptyMap(),
            currentDisplayResolution = 8
        )
    )
    val gridState: StateFlow<H3GridState> = _gridState.asStateFlow()

    private var cameraIdleJob: kotlinx.coroutines.Job? = null

    // ── Run State ─────────────────────────────────────────────────────────────

    @OptIn(ExperimentalCoroutinesApi::class)
    val currentRunStateWithCalories = demoModeManager.isDemoMode.flatMapLatest { isDemo ->
        if (isDemo) flowOf(demoDataProvider.demoRunStateWithCalories)
        else getCurrentRunStateWithCaloriesUseCase()
    }.stateIn(viewModelScope, SharingStarted.Lazily, CurrentRunStateWithCalories())

    @OptIn(ExperimentalCoroutinesApi::class)
    val runningDurationInMillis = demoModeManager.isDemoMode.flatMapLatest { isDemo ->
        if (isDemo) flowOf(3_900_000L)
        else trackingManager.trackingDurationInMs
    }.stateIn(viewModelScope, SharingStarted.Lazily, 0L)

    @OptIn(ExperimentalCoroutinesApi::class)
    val h3Polygons = demoModeManager.isDemoMode.flatMapLatest { isDemo ->
        if (isDemo) flowOf(demoDataProvider.demoH3Polygons)
        else h3Repository.h3GridState
    }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val isDemoMode = demoModeManager.isDemoMode
        .stateIn(viewModelScope, SharingStarted.Lazily, false)

    val territories = territoryEngine.currentTerritories

    // ── Initialisation ────────────────────────────────────────────────────────

    init {
        // Forward GPS location to H3 repository (real mode only)
        currentRunStateWithCalories
            .onEach { state ->
                if (demoModeManager.isDemoMode.value) return@onEach

                if (state.currentRunState.isTracking) {
                    territoryEngine.start(viewModelScope)
                }

                state.currentRunState.pathPoints.lastLocationPoint()?.let { point ->
                    Timber.d("Location → H3: ${point.locationInfo.latitude}, ${point.locationInfo.longitude}")
                    viewModelScope.launch(Dispatchers.Default) {
                        val h3Index = computeTrackingCellId(
                            point.locationInfo.latitude,
                            point.locationInfo.longitude,
                            _gridState.value.trackingResolution
                        )
                        onCellCaptured(h3Index, System.currentTimeMillis())
                    }

                    viewModelScope.launch(ioDispatcher) {
                        h3Repository.updateLocation(
                            point.locationInfo.latitude,
                            point.locationInfo.longitude
                        )
                    }
                }
            }
            .launchIn(viewModelScope)

        // Forward step count to H3 repository (real mode only)
        stepCounterSensor.stepCount
            .onEach { steps ->
                if (demoModeManager.isDemoMode.value) return@onEach
                viewModelScope.launch(ioDispatcher) {
                    h3Repository.updateStepCount(steps)
                }
            }
            .launchIn(viewModelScope)

        // Pause real tracking when demo mode is enabled
        demoModeManager.isDemoMode
            .onEach { isDemo -> if (isDemo) trackingManager.pauseTracking() }
            .launchIn(viewModelScope)

        viewModelScope.launch {
            capturedCellRepository.observeAll().collect { cells ->
                _gridState.update { old ->
                    old.copy(capturedCells = cells.associateBy { it.h3Index })
                }
            }
        }

        viewModelScope.launch {
            territoryRepository.observeAllOwned().collect { owned ->
                val map = owned.associateBy { it.hexId }
                territoryEngine.restorePersistedTerritories(map)
            }
        }
    }

    // ── Public Actions ────────────────────────────────────────────────────────

    fun playPauseTracking() {
        if (demoModeManager.isDemoMode.value) return
        if (currentRunStateWithCalories.value.currentRunState.isTracking) {
            trackingManager.pauseTracking()
        } else {
            territoryEngine.start(viewModelScope)

            // Reset session on first resume (i.e., run start)
            if (trackingManager.trackingDurationInMs.value == 0L) {
                h3Repository.resetSession()
                stepCounterSensor.start()
                Timber.d("New run session started — H3 and step sensor reset")
            }
            trackingManager.startResumeTracking()
        }
    }

    fun onCameraIdle(bounds: LatLngBounds, zoom: Float) {
        cameraIdleJob?.cancel()
        cameraIdleJob = viewModelScope.launch(Dispatchers.Default) {
            kotlinx.coroutines.delay(150)

            val oldResolution = _gridState.value.currentDisplayResolution

            val computedResolution = resolutionMapper.getDisplayResolution(zoom)
            var resolutionForState = computedResolution
            var cells = viewportGridComputer.computeVisibleCells(bounds, resolutionForState)

            var retries = 0
            while (cells.isEmpty() && resolutionForState > 0 && retries < 4) {
                resolutionForState -= 1
                cells = viewportGridComputer.computeVisibleCells(bounds, resolutionForState)
                retries += 1
            }

            val previous = _gridState.value
            val newBoundaries = cells
                .filterNot { previous.cellBoundaryCache.containsKey(it) }
                .associateWith { viewportGridComputer.getCellBoundary(it) }

            _gridState.update { old ->
                old.copy(
                    visibleCellIds = cells,
                    cellBoundaryCache = old.cellBoundaryCache + newBoundaries,
                    currentDisplayResolution = resolutionForState
                )
            }

            territoryEngine.onVisibleCellsChanged(cells)

            if (BuildConfig.DEBUG && oldResolution != resolutionForState) {
                Timber.d(
                    "H3 display resolution changed: %d -> %d at zoom %.2f (cells=%d)",
                    oldResolution,
                    resolutionForState,
                    zoom,
                    cells.size
                )
            }
        }
    }

    fun onCellCaptured(h3Index: String, timestamp: Long) {
        territoryEngine.onLocationHexUpdate(h3Index, timestamp)

        var updatedCell: CapturedCell? = null
        _gridState.update { state ->
            val existing = state.capturedCells[h3Index]
            updatedCell = if (existing == null) {
                CapturedCell(
                    h3Index = h3Index,
                    capturedAt = timestamp,
                    visitCount = 1
                )
            } else {
                existing.copy(visitCount = existing.visitCount + 1)
            }

            state.copy(
                capturedCells = state.capturedCells + (h3Index to checkNotNull(updatedCell))
            )
        }

        val cell = updatedCell ?: return
        viewModelScope.launch(Dispatchers.IO) {
            capturedCellRepository.upsert(cell)
        }
    }

    fun finishRun(bitmap: Bitmap) {
        if (demoModeManager.isDemoMode.value) return

        trackingManager.pauseTracking()
        stepCounterSensor.stop()

        saveRun(
            Run(
                img = bitmap,
                avgSpeedInKMH = currentRunStateWithCalories.value.currentRunState.distanceInMeters
                    .toBigDecimal()
                    .multiply(3600.toBigDecimal())
                    .divide(
                        if (runningDurationInMillis.value > 0)
                            runningDurationInMillis.value.toBigDecimal()
                        else java.math.BigDecimal.ONE,
                        2,
                        RoundingMode.HALF_UP
                    )
                    .toFloat(),
                distanceInMeters = currentRunStateWithCalories.value.currentRunState.distanceInMeters,
                durationInMillis = runningDurationInMillis.value,
                timestamp = Date(),
                caloriesBurned = currentRunStateWithCalories.value.caloriesBurnt
            )
        )
        territoryEngine.stop()
        trackingManager.stop()
    }

    private fun saveRun(run: Run) = appCoroutineScope.launch(ioDispatcher) {
        repository.insertRun(run)
    }

    private fun computeTrackingCellId(lat: Double, lng: Double, resolution: Int): String {
        val core = h3Core
        if (core != null) {
            return core.latLngToCellAddress(lat, lng, resolution)
        }

        return viewportGridComputer.fallbackCellAddress(lat, lng, resolution)
    }
}