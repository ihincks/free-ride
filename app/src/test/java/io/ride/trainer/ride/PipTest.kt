package io.ride.trainer.ride

import io.ride.trainer.data.Segment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The picture-in-picture window. See specs/05-ride.md. */
class PipTest {
    private val zoned = Segment(durationSec = 60, zone = 3, targetResistance = 30, targetCadence = 85)

    @Test // RIDE-35
    fun zoneShowsHeartRateColoredByClosenessThenTheNextTarget() {
        val r = pipReadings(zoned, LiveMetrics(heartRate = 150, cadenceRpm = 60), maxHr = 200, settling = false)
        assertEquals(listOf(PipKind.Zone, PipKind.Cadence), r.map { it.kind })
        assertEquals("Z3", r[0].label)
        assertEquals("150", r[0].value)
        assertEquals(Closeness.Good, r[0].closeness)
        assertEquals(3, r[0].zone)
        assertEquals("85 rpm", r[1].label)
        assertEquals(Closeness.Off, r[1].closeness)
        assertEquals(Closeness.Off, pipReadings(zoned, LiveMetrics(heartRate = 100), 200, false)[0].closeness)
    }

    @Test // RIDE-35, RIDE-21
    fun zoneIsGreyWhileSettlingAndDashedWithNoReading() {
        assertTrue(pipReadings(zoned, LiveMetrics(heartRate = 150), 200, settling = true)[0].settling)
        val none = pipReadings(zoned, LiveMetrics(), 200, false)[0]
        assertEquals("--", none.value)
        assertNull(none.closeness)
    }

    @Test // RIDE-35
    fun withoutMaxHeartRateAZoneLeavesCadenceAndResistance() {
        val r = pipReadings(zoned, LiveMetrics(cadenceRpm = 92, resistance = 30), maxHr = null, settling = false)
        assertEquals(listOf(PipKind.Cadence, PipKind.Resistance), r.map { it.kind })
        assertEquals("92", r[0].value)
        assertEquals(Closeness.Near, r[0].closeness)
        assertEquals("R30", r[1].label)
        assertEquals(Closeness.Good, r[1].closeness)
    }

    @Test // RIDE-35
    fun atMostTwoValues() {
        assertEquals(2, pipReadings(zoned, LiveMetrics(), 200, false).size)
        val r = pipReadings(Segment(durationSec = 60, targetResistance = 25), LiveMetrics(resistance = 26), null, false)
        assertEquals(listOf(PipKind.Resistance), r.map { it.kind })
        assertEquals("R25", r[0].label)
        assertEquals("26", r[0].value)
        assertEquals(Closeness.Good, r[0].closeness)
    }

    @Test // RIDE-35
    fun noTargetShowsPlainHeartRateOrNothing() {
        val free = pipReadings(null, LiveMetrics(heartRate = 120), null, false).single()
        assertEquals(PipKind.HeartRate, free.kind)
        assertEquals("bpm", free.label)
        assertEquals("120", free.value)
        assertNull(free.closeness)
        assertTrue(pipReadings(null, LiveMetrics(), 200, false).isEmpty())
        assertTrue(pipReadings(Segment(durationSec = 60, targetPower = 200), LiveMetrics(), null, false).isEmpty())
    }

    @Test // RIDE-35
    fun nextLineIsZoneOrResistanceAndLength() {
        assertEquals("Next · Z4 · 3 min", pipNextLine(Segment(durationSec = 180, zone = 4, targetResistance = 40)))
        assertEquals("Next · R40 · 45 s", pipNextLine(Segment(durationSec = 45, targetResistance = 40)))
        assertEquals("Next · 3 min", pipNextLine(Segment(durationSec = 180, targetCadence = 90)))
        assertNull(pipNextLine(null))
    }

    @Test // RIDE-35
    fun bottomLineIsPausedOrTheHint() {
        assertEquals("Paused", pipStatusLine(RideState(status = RideStatus.Paused, hint = CoachHint(HintKind.Hold))))
        assertEquals("Hold", pipStatusLine(RideState(status = RideStatus.Running, hint = CoachHint(HintKind.Hold))))
        assertNull(pipStatusLine(RideState(status = RideStatus.Running)))
        assertNull(pipStatusLine(RideState(status = RideStatus.Finished)))
    }

    @Test // RIDE-34
    fun autoEnterOnlyWhileARideIsOn() {
        assertTrue(pipAutoEnter(RideStatus.Running))
        assertTrue(pipAutoEnter(RideStatus.Paused))
        assertFalse(pipAutoEnter(RideStatus.Idle))
        assertFalse(pipAutoEnter(RideStatus.Finished))
    }
}
