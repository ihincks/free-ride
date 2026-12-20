package io.ride.trainer.ui

import io.ride.trainer.data.Segment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The ride screen's "Next" panel. See specs/05-ride.md. */
class NextLineTest {
    @Test // RIDE-7, RIDE-21
    fun nameAndDurationThenTargetsUnderneath() {
        val s = Segment(name = "Set 1 · 3/13", durationSec = 30, zone = 5, targetResistance = 50, targetCadence = 100)
        assertEquals("Set 1 · 3/13 · Very hard · 30 s", nextLine(s))
        assertEquals("R50 · 100 rpm", nextTargets(s))
    }

    @Test // RIDE-7
    fun noTargetsMeansNoSecondLine() {
        val s = Segment(name = "", durationSec = 240, zone = 4)
        assertEquals("Hard · 4 min", nextLine(s))
        assertNull(nextTargets(s))
    }
}
