package com.sdevprem.runtrack.domain.territory

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TerritoryStateMachineTest {

    private val machine = TerritoryStateMachine()

    @Test
    fun neutralToCapturing() {
        val now = 1000L
        val (territory, event) = machine.transition(
            current = null,
            event = StateMachineInput.DwellTick(
                hexId = "abc",
                stableCount = TerritoryStateMachine.DWELL_SAMPLES_REQUIRED
            ),
            now = now
        )

        assertEquals(TerritoryState.CAPTURING, territory.state)
        assertEquals(TerritoryStateMachine.CAPTURE_SCORE_PER_TICK, territory.controlScore)
        assertTrue(event is TerritoryEvent.CaptureBegan)
    }

    @Test
    fun capturingToOwned() {
        val current = HexTerritory(
            hexId = "abc",
            state = TerritoryState.CAPTURING,
            controlScore = 96,
            lastTouchedAt = 1000L,
            capturedAt = null,
            updatedAt = 1000L
        )

        val now = 2000L
        val (territory, event) = machine.transition(
            current = current,
            event = StateMachineInput.DwellTick(
                hexId = "abc",
                stableCount = TerritoryStateMachine.DWELL_SAMPLES_REQUIRED
            ),
            now = now
        )

        assertEquals(TerritoryState.OWNED, territory.state)
        assertEquals(TerritoryStateMachine.OWNED_THRESHOLD, territory.controlScore)
        assertEquals(now, territory.capturedAt)
        assertTrue(event is TerritoryEvent.CaptureCompleted)
    }

    @Test
    fun ownedToDecayingOnHexLeft() {
        val current = HexTerritory(
            hexId = "abc",
            state = TerritoryState.OWNED,
            controlScore = 100,
            lastTouchedAt = 1000L,
            capturedAt = 1000L,
            updatedAt = 1000L
        )

        val (territory, event) = machine.transition(
            current = current,
            event = StateMachineInput.HexLeft(hexId = "abc"),
            now = 1500L
        )

        assertEquals(TerritoryState.DECAYING, territory.state)
        assertTrue(event is TerritoryEvent.DecayBegan)
    }

    @Test
    fun decayingToNeutralOnDecayTick() {
        val current = HexTerritory(
            hexId = "abc",
            state = TerritoryState.DECAYING,
            controlScore = 1,
            lastTouchedAt = 1000L,
            capturedAt = 1000L,
            updatedAt = 1000L
        )

        val (territory, event) = machine.transition(
            current = current,
            event = StateMachineInput.DecayTick(hexId = "abc"),
            now = 2000L
        )

        assertEquals(TerritoryState.NEUTRAL, territory.state)
        assertEquals(0, territory.controlScore)
        assertTrue(event is TerritoryEvent.ScoreUpdated)
    }

    @Test
    fun dwellRejectedBeforeStableThreshold() {
        val (territory, event) = machine.transition(
            current = null,
            event = StateMachineInput.DwellTick(hexId = "abc", stableCount = 1),
            now = 1000L
        )

        assertEquals(TerritoryState.NEUTRAL, territory.state)
        assertEquals(0, territory.controlScore)
        assertNull(event)
    }
}
