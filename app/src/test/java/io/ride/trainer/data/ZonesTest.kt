package io.ride.trainer.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Effort zones. See specs/03-heart-rate.md. */
class ZonesTest {

    @Test // HR-9
    fun rangesFromMaxHeartRate() {
        assertEquals(95..113, Zones.range(1, 190))
        assertEquals(114..132, Zones.range(2, 190))
        assertEquals(133..151, Zones.range(3, 190))
        assertEquals(152..170, Zones.range(4, 190))
        assertEquals(171..190, Zones.range(5, 190))
        assertEquals("133–151 bpm", Zones.rangeText(3, 190))
        assertEquals("171+ bpm", Zones.rangeText(5, 190))
    }

    @Test // HR-9
    fun lowerBoundIsIncluded_zone5IsOpen_below50IsZero() {
        assertEquals(3, Zones.of(133, 190))
        assertEquals(2, Zones.of(132, 190))
        assertEquals(5, Zones.of(205, 190))
        assertEquals(0, Zones.of(94, 190))
    }

    @Test // HR-9
    fun plainNames() {
        assertEquals(listOf("Very easy", "Easy", "Steady", "Hard", "Very hard"), Zones.all.map(Zones::name))
        assertEquals("3 · Steady", Zones.label(3))
    }

    @Test // HR-8
    fun maxHeartRateMustBeSensible() {
        assertTrue(Zones.isValidMaxHr(100))
        assertTrue(Zones.isValidMaxHr(230))
        assertFalse(Zones.isValidMaxHr(99))
        assertFalse(Zones.isValidMaxHr(231))
    }

    @Test // HR-10
    fun heldMax_isBestLowOverTenSecondRuns() {
        val spike = List(9) { 150 } + 200 + List(9) { 150 }
        assertEquals(150, heldMaxHeartRate(spike))
        val held = List(5) { 150 } + List(10) { 175 } + List(5) { 150 }
        assertEquals(175, heldMaxHeartRate(held))
    }

    @Test // HR-10
    fun heldMax_gapsBreakTheRun() {
        assertNull(heldMaxHeartRate(List(5) { 180 } + null + List(5) { 180 }))
        assertNull(heldMaxHeartRate(emptyList()))
    }
}
