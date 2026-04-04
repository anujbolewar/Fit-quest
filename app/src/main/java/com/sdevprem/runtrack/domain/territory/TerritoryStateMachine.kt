package com.sdevprem.runtrack.domain.territory

import javax.inject.Inject

sealed class StateMachineInput {
    data class DwellTick(val hexId: String, val stableCount: Int) : StateMachineInput()
    data class HexLeft(val hexId: String) : StateMachineInput()
    data class DecayTick(val hexId: String) : StateMachineInput()
}

class TerritoryStateMachine @Inject constructor() {

    fun transition(
        current: HexTerritory?,
        event: StateMachineInput,
        now: Long = System.currentTimeMillis()
    ): Pair<HexTerritory, TerritoryEvent?> {
        return when (event) {
            is StateMachineInput.DwellTick -> onDwellTick(current, event, now)
            is StateMachineInput.HexLeft -> onHexLeft(current, event, now)
            is StateMachineInput.DecayTick -> onDecayTick(current, event, now)
        }
    }

    private fun onDwellTick(
        current: HexTerritory?,
        event: StateMachineInput.DwellTick,
        now: Long
    ): Pair<HexTerritory, TerritoryEvent?> {
        val normalizedCurrent = current?.normalizeScore()
        if (event.stableCount < DWELL_SAMPLES_REQUIRED) {
            return freshNeutral(event.hexId, now, normalizedCurrent) to null
        }

        if (normalizedCurrent == null || normalizedCurrent.state == TerritoryState.NEUTRAL) {
            val capturing = HexTerritory(
                hexId = event.hexId,
                ownerId = normalizedCurrent?.ownerId ?: DEFAULT_OWNER_ID,
                state = TerritoryState.CAPTURING,
                controlScore = CAPTURE_SCORE_PER_TICK.coerceIn(0, OWNED_THRESHOLD),
                lastTouchedAt = now,
                capturedAt = normalizedCurrent?.capturedAt,
                updatedAt = now
            )
            return capturing to TerritoryEvent.CaptureBegan(event.hexId)
        }

        if (
            normalizedCurrent.state == TerritoryState.CAPTURING ||
            normalizedCurrent.state == TerritoryState.OWNED ||
            normalizedCurrent.state == TerritoryState.DECAYING
        ) {
            val newScore = (normalizedCurrent.controlScore + CAPTURE_SCORE_PER_TICK)
                .coerceIn(0, OWNED_THRESHOLD)

            if (newScore >= OWNED_THRESHOLD && normalizedCurrent.state != TerritoryState.OWNED) {
                val owned = normalizedCurrent.copy(
                    state = TerritoryState.OWNED,
                    controlScore = OWNED_THRESHOLD,
                    lastTouchedAt = now,
                    capturedAt = now,
                    updatedAt = now
                )
                return owned to TerritoryEvent.CaptureCompleted(event.hexId, owned)
            }

            val resumedState = when (normalizedCurrent.state) {
                TerritoryState.OWNED -> TerritoryState.OWNED
                else -> TerritoryState.CAPTURING
            }

            val updated = normalizedCurrent.copy(
                state = resumedState,
                controlScore = newScore,
                lastTouchedAt = now,
                updatedAt = now
            )
            return updated to TerritoryEvent.ScoreUpdated(event.hexId, newScore)
        }

        return normalizedCurrent to null
    }

    private fun onHexLeft(
        current: HexTerritory?,
        event: StateMachineInput.HexLeft,
        now: Long
    ): Pair<HexTerritory, TerritoryEvent?> {
        val territory = freshNeutral(event.hexId, now, current?.normalizeScore())

        return when (territory.state) {
            TerritoryState.OWNED -> {
                val decaying = territory.copy(
                    state = TerritoryState.DECAYING,
                    lastTouchedAt = now,
                    updatedAt = now
                )
                decaying to TerritoryEvent.DecayBegan(event.hexId)
            }

            TerritoryState.CAPTURING -> {
                territory.copy(
                    state = TerritoryState.NEUTRAL,
                    controlScore = 0,
                    lastTouchedAt = now,
                    updatedAt = now
                ) to null
            }

            else -> territory to null
        }
    }

    private fun onDecayTick(
        current: HexTerritory?,
        event: StateMachineInput.DecayTick,
        now: Long
    ): Pair<HexTerritory, TerritoryEvent?> {
        val territory = freshNeutral(event.hexId, now, current?.normalizeScore())
        if (territory.state != TerritoryState.DECAYING) {
            return territory to null
        }

        val newScore = (territory.controlScore - DECAY_SCORE_PER_TICK)
            .coerceIn(0, OWNED_THRESHOLD)

        val newState = if (newScore == 0) TerritoryState.NEUTRAL else TerritoryState.DECAYING
        val decayed = territory.copy(
            state = newState,
            controlScore = newScore,
            updatedAt = now
        )
        return decayed to TerritoryEvent.ScoreUpdated(event.hexId, newScore)
    }

    private fun freshNeutral(
        hexId: String,
        now: Long,
        current: HexTerritory?
    ): HexTerritory {
        return current ?: HexTerritory(
            hexId = hexId,
            ownerId = DEFAULT_OWNER_ID,
            state = TerritoryState.NEUTRAL,
            controlScore = 0,
            lastTouchedAt = now,
            capturedAt = null,
            updatedAt = now
        )
    }

    private fun HexTerritory.normalizeScore(): HexTerritory {
        return copy(controlScore = controlScore.coerceIn(0, OWNED_THRESHOLD))
    }

    companion object {
        const val DWELL_SAMPLES_REQUIRED = 3
        const val CAPTURE_SCORE_PER_TICK = 8
        const val DECAY_SCORE_PER_TICK = 2
        const val OWNED_THRESHOLD = 100
        const val TICK_INTERVAL_MS = 2000L
        private const val DEFAULT_OWNER_ID = "local_player"
    }
}
