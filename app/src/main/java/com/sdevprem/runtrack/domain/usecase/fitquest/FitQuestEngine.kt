package com.sdevprem.runtrack.domain.usecase.fitquest

import com.sdevprem.runtrack.data.demo.DemoDataProvider
import com.sdevprem.runtrack.data.repository.DefaultH3Repository
import com.sdevprem.runtrack.data.repository.H3RunStats
import com.sdevprem.runtrack.data.repository.fitquest.FitQuestRepository
import com.sdevprem.runtrack.data.tracking.sensor.DefaultStepCounterSensor
import com.sdevprem.runtrack.domain.demo.DemoModeManager
import com.sdevprem.runtrack.domain.model.fitquest.AchievementUnlock
import com.sdevprem.runtrack.domain.model.fitquest.FitQuestEvent
import com.sdevprem.runtrack.domain.model.fitquest.ObjectiveDefinition
import com.sdevprem.runtrack.domain.model.fitquest.ObjectivePeriod
import com.sdevprem.runtrack.domain.model.fitquest.ObjectiveProgress
import com.sdevprem.runtrack.domain.model.fitquest.ObjectiveType
import com.sdevprem.runtrack.domain.territory.TerritoryEngine
import com.sdevprem.runtrack.domain.territory.TerritoryEvent
import com.sdevprem.runtrack.domain.tracking.TrackingManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FitQuestEngine @Inject constructor(
    private val trackingManager: TrackingManager,
    private val h3Repository: DefaultH3Repository,
    private val stepCounterSensor: DefaultStepCounterSensor,
    private val demoModeManager: DemoModeManager,
    private val demoDataProvider: DemoDataProvider,
    private val fitQuestRepository: FitQuestRepository,
    private val territoryEngine: TerritoryEngine,
    injectedObjectiveDefinitions: List<ObjectiveDefinition>
) {

    private val objectiveDefinitions: List<ObjectiveDefinition> =
        injectedObjectiveDefinitions.ifEmpty { builtInObjectiveDefinitions() }

    private val _events = MutableSharedFlow<FitQuestEvent>(replay = 0)
    val events: SharedFlow<FitQuestEvent> = _events

    private val collectionJobs = mutableListOf<Job>()

    fun start(scope: CoroutineScope) {
        if (collectionJobs.any { it.isActive }) return

        val streams = resolveStreams()

        val objectiveEvaluationJob = combine(
            streams.distance,
            streams.elapsedTime,
            streams.stepCount,
            streams.h3RunStats
        ) { distance, elapsedTime, steps, h3Stats ->
            EngineState(
                distance = distance,
                elapsedTime = elapsedTime,
                steps = steps,
                h3Stats = h3Stats
            )
        }.onEach { state ->
            evaluateObjectives(state)
        }.launchIn(scope)

        val milestoneTriggerJob = streams.stepMilestones
            .onEach {
                triggerObjectiveEvaluation(streams)
            }
            .launchIn(scope)

        val territoryEventsJob = scope.launch {
            territoryEngine.events.collect { event ->
                when (event) {
                    is TerritoryEvent.CaptureCompleted -> {
                        onHexOwned(event.hexId, streams)
                    }

                    else -> {
                        // Other territory events are intentionally not bound to FitQuest yet.
                    }
                }
            }
        }

        collectionJobs += objectiveEvaluationJob
        collectionJobs += milestoneTriggerJob
        collectionJobs += territoryEventsJob
    }

    fun stop() {
        collectionJobs.forEach { it.cancel() }
        collectionJobs.clear()
    }

    private fun resolveStreams(): ResolvedStreams {
        val isDemoMode = demoModeManager.isDemoMode

        val distanceFlow = isDemoMode.flatMapLatest { isDemo ->
            if (isDemo) {
                flowOf(demoDataProvider.demoRunStateWithCalories.currentRunState.distanceInMeters.toDouble())
            } else {
                trackingManager.currentRunState.map { it.distanceInMeters.toDouble() }
            }
        }

        val elapsedTimeFlow = isDemoMode.flatMapLatest { isDemo ->
            if (isDemo) flowOf(3_900_000L)
            else trackingManager.trackingDurationInMs
        }

        val stepCountFlow = isDemoMode.flatMapLatest { isDemo ->
            if (isDemo) flowOf(3_200)
            else stepCounterSensor.stepCount
        }

        val stepMilestonesFlow = isDemoMode.flatMapLatest { isDemo ->
            if (isDemo) flowOf(500, 1000, 2000)
            else stepCounterSensor.stepMilestones
        }

        val h3StatsFlow = isDemoMode.flatMapLatest { isDemo ->
            if (isDemo) {
                flowOf(
                    H3RunStats(
                        newHexesThisRun = demoDataProvider.demoH3Polygons.size.coerceAtMost(6),
                        totalUniqueHexesThisWeek = demoDataProvider.demoH3Polygons.size.coerceAtLeast(10)
                    )
                )
            } else {
                h3Repository.runStats
            }
        }

        return ResolvedStreams(
            distance = distanceFlow,
            elapsedTime = elapsedTimeFlow,
            stepCount = stepCountFlow,
            stepMilestones = stepMilestonesFlow,
            h3RunStats = h3StatsFlow
        )
    }

    private suspend fun evaluateObjectives(state: EngineState) {
        val now = System.currentTimeMillis()

        for (definition in objectiveDefinitions) {
            val current = when (definition.type) {
                ObjectiveType.STEPS -> state.steps.toDouble()
                ObjectiveType.HEX_UNLOCK -> {
                    if (definition.period == ObjectivePeriod.WEEKLY) {
                        state.h3Stats.totalUniqueHexesThisWeek.toDouble()
                    } else {
                        state.h3Stats.newHexesThisRun.toDouble()
                    }
                }
                ObjectiveType.COMBINED -> {
                    val stepsCondition = state.steps >= 3000
                    val hexCondition = state.h3Stats.newHexesThisRun >= 5
                    if (stepsCondition && hexCondition) 1.0 else 0.0
                }
                ObjectiveType.DISTANCE -> state.distance
                ObjectiveType.STREAK -> 0.0
            }

            val existing = fitQuestRepository.observeProgress(definition.id).first()
            val completedAlready = existing?.completedAt
            val reached = current >= definition.target
            val completedAt = completedAlready ?: if (reached) now else null

            val progress = ObjectiveProgress(
                objectiveId = definition.id,
                current = current,
                target = definition.target,
                lastUpdated = now,
                completedAt = completedAt
            )

            fitQuestRepository.upsertProgress(progress)
            _events.emit(FitQuestEvent.ProgressUpdated(progress))

            if (completedAlready == null && completedAt != null && !fitQuestRepository.isUnlocked(definition.id)) {
                val unlock = AchievementUnlock(
                    achievementId = definition.id,
                    unlockedAt = completedAt,
                    runId = null
                )
                fitQuestRepository.recordUnlock(unlock)
                _events.emit(FitQuestEvent.AchievementUnlocked(unlock))
            }
        }
    }

    private suspend fun onHexOwned(hexId: String, streams: ResolvedStreams) {
        triggerObjectiveEvaluation(streams)
    }

    private suspend fun triggerObjectiveEvaluation(streams: ResolvedStreams) {
        val state = EngineState(
            distance = streams.distance.first(),
            elapsedTime = streams.elapsedTime.first(),
            steps = streams.stepCount.first(),
            h3Stats = streams.h3RunStats.first()
        )
        evaluateObjectives(state)
    }

    private fun builtInObjectiveDefinitions(): List<ObjectiveDefinition> {
        return listOf(
            ObjectiveDefinition(
                id = "steps_500_run",
                type = ObjectiveType.STEPS,
                target = 500.0,
                period = ObjectivePeriod.RUN,
                points = 10,
                title = "First 500 Steps",
                description = "Take 500 steps in a single run"
            ),
            ObjectiveDefinition(
                id = "steps_1000_run",
                type = ObjectiveType.STEPS,
                target = 1000.0,
                period = ObjectivePeriod.RUN,
                points = 20,
                title = "1K Steps",
                description = "Take 1000 steps in a single run"
            ),
            ObjectiveDefinition(
                id = "hex_3_run",
                type = ObjectiveType.HEX_UNLOCK,
                target = 3.0,
                period = ObjectivePeriod.RUN,
                points = 15,
                title = "Hex Explorer I",
                description = "Unlock 3 new hexes in a run"
            ),
            ObjectiveDefinition(
                id = "hex_5_run",
                type = ObjectiveType.HEX_UNLOCK,
                target = 5.0,
                period = ObjectivePeriod.RUN,
                points = 25,
                title = "Hex Explorer II",
                description = "Unlock 5 new hexes in a run"
            ),
            ObjectiveDefinition(
                id = "hex_week_10",
                type = ObjectiveType.HEX_UNLOCK,
                target = 10.0,
                period = ObjectivePeriod.WEEKLY,
                points = 50,
                title = "Weekly Mapper",
                description = "Unlock 10 unique hexes this week"
            ),
            ObjectiveDefinition(
                id = "combo_steps_hex",
                type = ObjectiveType.COMBINED,
                target = 1.0,
                period = ObjectivePeriod.RUN,
                points = 40,
                title = "Combo Master",
                description = "Take 3000 steps and unlock 5 hexes in the same run"
            )
        )
    }

    private data class ResolvedStreams(
        val distance: Flow<Double>,
        val elapsedTime: Flow<Long>,
        val stepCount: Flow<Int>,
        val stepMilestones: Flow<Int>,
        val h3RunStats: Flow<H3RunStats>
    )

    private data class EngineState(
        val distance: Double,
        val elapsedTime: Long,
        val steps: Int,
        val h3Stats: H3RunStats
    )
}
