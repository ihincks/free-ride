package io.ride.trainer.ride

import io.ride.trainer.data.Segment
import io.ride.trainer.data.Workout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The ride service, its notification and the wake lock. See specs/05-ride.md. */
class RideNoticeTest {
    private val workout = Workout(
        name = "Tempo Builder",
        segments = listOf(
            Segment(durationSec = 120, zone = 3, targetResistance = 30, targetCadence = 85),
            Segment(durationSec = 60),
        ),
    )

    @Test // RIDE-40
    fun runningShowsTheSegmentAndCountsDownToItsEnd() {
        val n = rideNotice(RideState(workout = workout, status = RideStatus.Running, segmentElapsedMs = 30_000))
        assertEquals("Tempo Builder", n.title)
        assertEquals("Z3 · R30 · 85 rpm", n.text)
        assertEquals(90_000L, n.chronoOffsetMs)
        assertTrue(n.countDown)
        assertFalse(n.paused)
    }

    @Test // RIDE-40
    fun segmentWithNoTargetsHasNoText() {
        val n = rideNotice(RideState(workout = workout, status = RideStatus.Running, segmentIndex = 1))
        assertNull(n.text)
        assertEquals("200 W", segmentTargets(Segment(targetPower = 200)))
    }

    @Test // RIDE-40, RIDE-20
    fun freeRideCountsUpFromItsStart() {
        val n = rideNotice(RideState(status = RideStatus.Running, totalElapsedMs = 75_000))
        assertEquals(FREE_RIDE_NAME, n.title)
        assertNull(n.text)
        assertEquals(-75_000L, n.chronoOffsetMs)
        assertFalse(n.countDown)
    }

    @Test // RIDE-40
    fun pausedSaysSoWithNoChronometer() {
        val n = rideNotice(RideState(workout = workout, status = RideStatus.Paused, segmentElapsedMs = 30_000))
        assertEquals("Paused", n.text)
        assertNull(n.chronoOffsetMs)
        assertTrue(n.paused)
    }

    @Test // RIDE-40
    fun noticeIsPostedAgainOnlyOnASegmentOrPauseChange() {
        val a = RideState(workout = workout, status = RideStatus.Running, segmentElapsedMs = 1_000)
        assertEquals(rideNoticeKey(a), rideNoticeKey(a.copy(segmentElapsedMs = 5_000, totalElapsedMs = 5_000)))
        assertNotEquals(rideNoticeKey(a), rideNoticeKey(a.copy(segmentIndex = 1)))
        assertNotEquals(rideNoticeKey(a), rideNoticeKey(a.copy(status = RideStatus.Paused)))
    }

    @Test // RIDE-39
    fun serviceRunsWhileARideIsOn() {
        assertTrue(rideServiceOn(RideStatus.Running))
        assertTrue(rideServiceOn(RideStatus.Paused))
        assertFalse(rideServiceOn(RideStatus.Idle))
        assertFalse(rideServiceOn(RideStatus.Finished))
    }

    @Test // RIDE-41
    fun wakeLockOnlyWhileRunning() {
        assertTrue(holdWakeLock(RideStatus.Running))
        assertFalse(holdWakeLock(RideStatus.Paused))
        assertFalse(holdWakeLock(RideStatus.Idle))
        assertFalse(holdWakeLock(RideStatus.Finished))
    }
}
