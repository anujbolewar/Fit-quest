package com.sdevprem.runtrack.domain.territory

import com.sdevprem.runtrack.data.repository.territory.TerritoryRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TerritoryEngine @Inject constructor(
    private val repository: TerritoryRepository,
    private val stateMachine: TerritoryStateMachine,
    private val adjacencyChecker: AdjacencyChecker
) {

    private val _events = MutableSharedFlow<TerritoryEvent>(replay = 0)
    val events: SharedFlow<TerritoryEvent> = _events.asSharedFlow()

    private val _currentTerritories = MutableStateFlow<Map<String, HexTerritory>>(emptyMap())
    val currentTerritories: StateFlow<Map<String, HexTerritory>> = _currentTerritories.asStateFlow()

    private var currentHexId: String? = null
    private var stableHexId: String? = null
    private var stableCount: Int = 0
    private var lastHexTransitionAt: Long = 0L

    private var dwellTickJob: Job? = null
    private var decayTickJob: Job? = null
    private var visibleObservationJob: Job? = null

    private var runtimeScope: CoroutineScope? = null

    fun start(scope: CoroutineScope) {
        if (runtimeScope != null) return
        runtimeScope = scope

        startDecayTicker(scope)
    }

    fun stop() {
        dwellTickJob?.cancel()
        decayTickJob?.cancel()
        visibleObservationJob?.cancel()

        dwellTickJob = null
        decayTickJob = null
        visibleObservationJob = null

        currentHexId = null
        stableHexId = null
        stableCount = 0
        lastHexTransitionAt = 0L

        runtimeScope = null
    }

    fun onLocationHexUpdate(hexId: String, timestamp: Long = System.currentTimeMillis()) {
        val scope = runtimeScope ?: return

        if (hexId == stableHexId) {
            stableCount += 1
        }

        if (hexId != currentHexId) {
            if ((timestamp - lastHexTransitionAt) < HEX_TRANSITION_COOLDOWN_MS) {
                return
            }

            val previousHex = currentHexId
            if (previousHex != null) {
                scope.launch(Dispatchers.IO) {
                    val current = _currentTerritories.value[previousHex]
                    val (updated, event) = stateMachine.transition(
                        current = current,
                        event = StateMachineInput.HexLeft(previousHex),
                        now = timestamp
                    )
                    repository.upsertTerritory(updated)
                    _currentTerritories.update { it + (previousHex to updated) }
                    event?.let { _events.emit(it) }
                }
            }

            currentHexId = hexId
            stableCount = 1
            lastHexTransitionAt = timestamp
            stableHexId = null
        }

        if (hexId == currentHexId && hexId != stableHexId) {
            stableCount += 1

            if (stableCount >= STABLE_SAMPLE_REQUIRED) {
                val ownedIds = _currentTerritories.value
                    .filter { it.value.state == TerritoryState.OWNED }
                    .keys

                if (!adjacencyChecker.canCapture(hexId, ownedIds)) {
                    Timber.d("Territory: $hexId blocked by adjacency rule")
                    return
                }

                stableHexId = hexId
                cancelDwellTicker()
                startDwellTicker(hexId, scope)
            }
        }
    }

    fun onVisibleCellsChanged(cellIds: Set<String>) {
        val scope = runtimeScope ?: return

        visibleObservationJob?.cancel()
        visibleObservationJob = scope.launch(Dispatchers.IO + SupervisorJob()) {
            repository.observeVisibleTerritories(cellIds).collect { territories ->
                val map = territories.associateBy { it.hexId }
                _currentTerritories.update { old -> old + map }
            }
        }
    }

    fun restorePersistedTerritories(territories: Map<String, HexTerritory>) {
        _currentTerritories.update { current ->
            territories + current
        }
    }

    private fun startDwellTicker(hexId: String, scope: CoroutineScope) {
        dwellTickJob = scope.launch(Dispatchers.IO) {
            while (isActive) {
                delay(TerritoryStateMachine.TICK_INTERVAL_MS)

                val current = _currentTerritories.value[hexId]
                val (updated, event) = stateMachine.transition(
                    current = current,
                    event = StateMachineInput.DwellTick(hexId, stableCount)
                )

                repository.upsertTerritory(updated)
                _currentTerritories.update { it + (hexId to updated) }
                event?.let { _events.emit(it) }
            }
        }
    }

    private fun startDecayTicker(scope: CoroutineScope) {
        decayTickJob = scope.launch(Dispatchers.IO) {
            while (isActive) {
                delay(30_000L)

                val decaying = repository.getAllDecaying()
                decaying.forEach { territory ->
                    if (territory.hexId == stableHexId) return@forEach

                    val (updated, event) = stateMachine.transition(
                        current = territory,
                        event = StateMachineInput.DecayTick(territory.hexId)
                    )

                    repository.upsertTerritory(updated)
                    _currentTerritories.update { it + (territory.hexId to updated) }
                    event?.let { _events.emit(it) }
                }
            }
        }
    }

    private fun cancelDwellTicker() {
        dwellTickJob?.cancel()
        dwellTickJob = null
    }

    companion object {
        private const val HEX_TRANSITION_COOLDOWN_MS = 2500L
        private const val STABLE_SAMPLE_REQUIRED = 3
    }
}
