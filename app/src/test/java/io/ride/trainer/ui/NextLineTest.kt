package io.ride.trainer.ui

import io.ride.trainer.data.Segment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The ride screen's segment title and "Next" panel. See specs/05-ride.md. */
class NextLineTest {
    @Test // RIDE-7
    fun nextIsNameDurationAndTargetsOnOneLine() {
        val s = Segment(name = "Set 1 · 3/13", durationSec = 30, zone = 5, targetResistance = 50, targetCadence = 100)
        assertEquals("Set 1 · 3/13 · 30 s · R50 · 100 rpm", nextLine(s))
    }

    @Test // RIDE-7, RIDE-21
    fun nextLeavesTheZoneToThePill() {
        assertEquals("4 min", nextLine(Segment(name = "", durationSec = 240, zone = 4)))
        assertEquals("4 min", nextLine(Segment(name = "Hard", durationSec = 240, zone = 4)))
        assertEquals("Segment · 1 min", nextLine(Segment(name = "", durationSec = 60)))
    }

    @Test // RIDE-7
    fun segmentTitleIsLeftOutWhenItAddsNothing() {
        assertEquals("Climb", segmentTitle(Segment(name = "Climb", durationSec = 60, zone = 4), 2))
        assertNull(segmentTitle(Segment(name = "", durationSec = 60, zone = 4), 2))
        assertNull(segmentTitle(Segment(name = "hard", durationSec = 60, zone = 4), 2))
        assertEquals("Segment 3", segmentTitle(Segment(name = "", durationSec = 60), 2))
    }
}
