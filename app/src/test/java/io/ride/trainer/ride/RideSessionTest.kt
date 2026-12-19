package io.ride.trainer.ride

import io.ride.trainer.data.Program
import io.ride.trainer.data.Segment
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The ride timer, driven by a fake clock. The scope is cancelled so the tick loop never runs;
 * pause() ticks the session explicitly.
 */
class RideSessionTest {
    private var now = 1_000L
    private var saved: Pair<RideRecord, RideTrack>? = null
    private val metrics = LiveMetrics(powerW = 150, cadenceRpm = 85, resistance = 30, heartRate = 130)
    private val session = RideSession(
        scope = CoroutineScope(Job()).also { it.cancel() },
        metrics = { metrics },
        cues = object : RideSession.Cues {
            override fun countdown() {}
            override fun segmentChange() {}
            override fun finished() {}
        },
        onFinished = { r, t -> saved = r to t },
        clock = { now },
        wallClock = { 1_765_000_000_000L },
    )
    private val program = Program(
        id = "p1", name = "Two",
        segments = listOf(Segment(durationSec = 60), Segment(durationSec = 60)),
    )

    private fun rideFor(ms: Long) {
        now += ms
        session.pause()
        session.resume()
    }

    @Test // RIDE-19
    fun samplesFollowProgramTime_acrossSegments() {
        session.start(program)
        rideFor(10_000)
        rideFor(49_900)
        rideFor(200)
        rideFor(1_000)
        assertEquals(listOf(10, 59, 60, 61), session.samples.value.map { it.posSec })
        assertEquals(1, session.state.value.segmentIndex)
    }

    @Test // HIST-1
    fun finishedRideIsSaved_withSamplesAndSegments() {
        session.start(program)
        rideFor(5_000)
        rideFor(1_000)
        session.stop()
        val (record, track) = saved!!
        assertEquals("p1", record.programId)
        assertEquals("Two", record.summary.programName)
        assertEquals(6, record.summary.durationSec)
        assertEquals(1_765_000_000_000L, record.startedAt)
        assertEquals(150, record.summary.avgPower)
        assertEquals(2, track.segments.size)
        assertEquals(listOf(5, 6), track.pos)
        assertEquals(record, session.summary.value)
    }

    @Test // HIST-1
    fun rideUnderOneSecond_isNotSaved() {
        session.start(null)
        rideFor(500)
        session.stop()
        assertNull(saved)
    }

    @Test // RIDE-4
    fun pausedTimeDoesNotCount() {
        session.start(null)
        rideFor(3_000)
        session.pause()
        now += 60_000
        session.resume()
        rideFor(1_000)
        assertEquals(4_000, session.state.value.totalElapsedMs)
    }
}
