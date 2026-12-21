package io.ride.trainer.ride

import io.ride.trainer.data.Segment
import io.ride.trainer.data.Workout
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Zone 3 at max 190 is 133–151 bpm (HR-9). */
class ZoneCoachTest {
    private val zone3 = Segment(durationSec = 300, zone = 3)
    private val live = LiveMetrics(cadenceRpm = 85, resistance = 30)

    private fun flat(bpm: Int, n: Int = 20) = List<Int?>(n) { bpm }
    private fun ramp(from: Int, perSec: Double, n: Int = 20) = List<Int?>(n) { (from + it * perSec).toInt() }

    @Test // RIDE-30
    fun projection_needsTenReadingsAndALatestOne() {
        assertEquals(140.0, projectedHeartRate(flat(140))!!, 0.01)
        assertNull(projectedHeartRate(flat(140, 9)))
        assertNull(projectedHeartRate(flat(140) + listOf(null)))
        val gappy = List(20) { if (it % 2 == 0) null else 140 }
        assertEquals(140.0, projectedHeartRate(gappy)!!, 0.01)
    }

    @Test // RIDE-30
    fun projection_extendsTheSlopeThirtySeconds() {
        // 1 bpm/s: latest 119, projected 149.
        assertEquals(149.0, projectedHeartRate(ramp(100, 1.0))!!, 0.01)
    }

    @Test // RIDE-31
    fun hints_fromProjectedAndLatest() {
        assertNull(zoneHint(flat(140), zone3, 190, live))
        assertEquals(CoachHint(HintKind.Push, HintStep.Resistance), zoneHint(flat(120), zone3, 190, live))
        assertEquals(CoachHint(HintKind.EaseOff, HintStep.Resistance), zoneHint(flat(160), zone3, 190, live))
        // Below the zone but rising into it: hold.
        assertEquals(CoachHint(HintKind.Hold), zoneHint(ramp(100, 1.0), zone3, 190, live))
        // In the zone but heading over it: ease off before it overshoots.
        assertEquals(HintKind.EaseOff, zoneHint(ramp(130, 1.0), zone3, 190, live)?.kind)
        // Above the zone and falling into it: hold.
        assertEquals(CoachHint(HintKind.Hold), zoneHint(ramp(170, -0.5), zone3, 190, live))
    }

    @Test // RIDE-31
    fun zone5_hasNoTop() {
        assertNull(zoneHint(ramp(175, 1.0), Segment(durationSec = 60, zone = 5), 190, live))
    }

    @Test // RIDE-31
    fun steps_preferCadenceWhenItsTheProblem() {
        val slow = LiveMetrics(cadenceRpm = 65, resistance = 30)
        assertEquals("Push · pedal faster", zoneHint(flat(120), zone3, 190, slow)?.text)
        assertEquals("Push · try +5", zoneHint(flat(120), zone3, 190, LiveMetrics(resistance = 30))?.text)
        // With a cadence target, "too slow" is more than 5 below it.
        val strength = zone3.copy(targetCadence = 60)
        assertEquals("Push · try +5", zoneHint(flat(120), strength, 190, slow)?.text)
        assertEquals("Push · pedal faster", zoneHint(flat(120), strength, 190, LiveMetrics(cadenceRpm = 54))?.text)
        assertEquals("Ease off · try −5", zoneHint(flat(160), zone3, 190, live)?.text)
        assertEquals("Ease off · pedal slower", zoneHint(flat(160), zone3, 190, LiveMetrics(resistance = 5))?.text)
    }

    @Test // RIDE-29
    fun noHintWithoutAZone() {
        assertNull(zoneHint(flat(120), Segment(durationSec = 60), 190, live))
    }

    private val push = CoachHint(HintKind.Push, HintStep.Resistance)

    /** Runs [n] seconds of [hint] from [startSec], mid-segment; returns how many chimes. */
    private fun ZoneCoach.run(hint: CoachHint?, n: Int, startSec: Int, m: LiveMetrics = live, segSec: Int = 60) =
        (0 until n).count { step(hint, m, startSec + it, segSec + it, 200) }

    @Test // RIDE-32
    fun hintShowsAfterFiveSteadySamples_andChimesOnce() {
        val coach = ZoneCoach()
        assertEquals(0, coach.run(push, 4, 0))
        assertNull(coach.hint)
        assertEquals(1, coach.run(push, 10, 4))
        assertEquals(push, coach.hint)
        // A flicker shorter than 5 samples doesn't change it.
        coach.run(null, 4, 14)
        assertEquals(push, coach.hint)
        coach.run(null, 5, 18)
        assertNull(coach.hint)
    }

    @Test // RIDE-32
    fun followingAStep_clearsIt_andCoolsDown() {
        val coach = ZoneCoach()
        coach.run(push, 5, 0)
        assertEquals(push, coach.hint)
        assertFalse(coach.step(push, live.copy(resistance = 33), 5, 65, 200))
        assertNull(coach.hint)
        // Still too low, but no new Push for 30 s; Hold may show.
        assertEquals(0, coach.run(push, 25, 6, live.copy(resistance = 33)))
        assertNull(coach.hint)
        assertEquals(1, coach.run(CoachHint(HintKind.Hold), 5, 10, live.copy(resistance = 33)))
        val c2 = ZoneCoach()
        c2.run(push, 5, 0)
        c2.step(push, live.copy(resistance = 33), 5, 65, 200)
        assertEquals(1, c2.run(push, 10, 35, live.copy(resistance = 33)))
    }

    @Test // RIDE-32
    fun aSmallTurnIsNotFollowing() {
        val coach = ZoneCoach()
        coach.run(push, 5, 0)
        coach.step(push, live.copy(resistance = 32), 5, 65, 200)
        assertEquals(push, coach.hint)
    }

    @Test // RIDE-29
    fun noNewHintAtTheStartOrEndOfASegment() {
        val coach = ZoneCoach()
        assertEquals(0, coach.run(push, 10, 0, segSec = 0))
        assertNull(coach.hint)
        assertTrue(coach.step(push, live, 10, 10, 200))
        val late = ZoneCoach()
        assertEquals(0, (0 until 10).count { late.step(push, live, it, 100, 5) })
        assertNull(late.hint)
    }

    // RideSession wiring.

    private var now = 1_000L
    private var chimes = 0
    private var hr: Int? = 120
    private val session = RideSession(
        scope = CoroutineScope(Job()).also { it.cancel() },
        metrics = { LiveMetrics(cadenceRpm = 85, resistance = 30, heartRate = hr) },
        cues = object : RideSession.Cues {
            override fun countdown() {}
            override fun segmentChange() {}
            override fun finished() {}
            override fun coachHint() { chimes++ }
        },
        clock = { now },
        maxHr = { 190 },
    )

    private fun rideSeconds(n: Int) = repeat(n) {
        now += 1_000
        session.tick()
    }

    @Test // RIDE-29, RIDE-33
    fun session_showsHintAndChimes_pauseClears() {
        session.start(Workout(id = "w", name = "Z", segments = listOf(zone3, zone3)))
        rideSeconds(15)
        assertEquals(push, session.state.value.hint)
        assertEquals(1, chimes)
        session.pause()
        assertNull(session.state.value.hint)
    }

    @Test // RIDE-29
    fun session_noHintWithoutMaxHr() {
        val s = RideSession(
            scope = CoroutineScope(Job()).also { it.cancel() },
            metrics = { LiveMetrics(heartRate = 120) },
            cues = object : RideSession.Cues {
                override fun countdown() {}
                override fun segmentChange() {}
                override fun finished() {}
            },
            clock = { now },
        )
        s.start(Workout(id = "w", name = "Z", segments = listOf(zone3)))
        repeat(20) { now += 1_000; s.tick() }
        assertNull(s.state.value.hint)
    }
}
