package io.ride.trainer.ride

import io.ride.trainer.data.Workout
import io.ride.trainer.data.Segment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** Ride samples, summary and chart math. See specs/05-ride.md. */
class RideDataTest {

    private val workout = Workout(
        name = "P",
        segments = listOf(
            Segment(durationSec = 60, targetResistance = 20, targetCadence = 90),
            Segment(durationSec = 120, targetResistance = 40, targetPower = 200),
        ),
    )

    @Test // RIDE-12
    fun summarize_averagesAndMaxima_skipZeroCadence() {
        val s = summarize(
            "P", 3,
            listOf(
                RideSample(0, powerW = 100, cadenceRpm = 0, heartRate = 120),
                RideSample(1, powerW = 200, cadenceRpm = 80, heartRate = 130),
                RideSample(2, powerW = null, cadenceRpm = 90, heartRate = null),
            ),
            kcal = 12,
        )
        assertEquals(150, s.avgPower)
        assertEquals(200, s.maxPower)
        assertEquals(85, s.avgCadence)
        assertEquals(125, s.avgHeartRate)
        assertEquals(130, s.maxHeartRate)
        assertEquals(12, s.kcal)
    }

    @Test // RIDE-12
    fun summarize_noData_isNull() {
        val s = summarize("P", 0, emptyList(), null)
        assertNull(s.avgPower)
        assertNull(s.maxHeartRate)
        assertNull(s.avgCadence)
    }

    @Test // RIDE-19
    fun timeAxis_programUsesTotal_freeRideGrows() {
        assertEquals(180, timeAxisEndSec(workout.segments, 30))
        assertEquals(600, timeAxisEndSec(emptyList(), 30))
        assertEquals(900, timeAxisEndSec(emptyList(), 900))
    }

    @Test // RIDE-19
    fun position_isProgramTime() {
        val mid = RideState(workout = workout, segmentIndex = 1, segmentElapsedMs = 5_000, totalElapsedMs = 20_000)
        // 5 s into the second segment is 60 s + 5 s along the program.
        assertEquals(65_000, mid.positionMs)
        assertEquals(42_000, RideState(totalElapsedMs = 42_000).positionMs)
    }

    @Test // RIDE-17
    fun spans_followSegments() {
        val sp = spans(workout.segments)
        assertEquals(listOf(0 to 60, 60 to 180), sp.map { it.startSec to it.endSec })
    }

    @Test // RIDE-17
    fun slope_flatBandClimbsAndDescents() {
        assertEquals(0, slope(30))
        assertEquals(0, slope(33))
        assertEquals(0, slope(27))
        assertEquals(1, slope(34))
        assertEquals(-1, slope(26))
        assertEquals(37, slope(70))
        assertEquals(-12, slope(15))
        assertEquals(0, slope(null))
    }

    @Test // RIDE-17
    fun programTerrain_descendsThenClimbs() {
        // 60 s at 20 (slope -7) descends 420; then 120 s at 40 (slope +7) climbs 840.
        assertEquals(listOf(0 to 0f, 60 to -420f, 180 to 420f), workoutTerrain(spans(workout.segments)))
    }

    @Test // RIDE-17
    fun programTerrain_noTargetAndFlatBandAreFlat() {
        val t = workoutTerrain(
            spans(listOf(Segment(durationSec = 30), Segment(durationSec = 30, targetResistance = 31)))
        )
        assertEquals(listOf(0 to 0f, 30 to 0f, 60 to 0f), t)
    }

    @Test // RIDE-17
    fun rideTerrain_usesActualResistance_missingIsFlat() {
        val t = rideTerrain(listOf(RideSample(0, resistance = 10), RideSample(1), RideSample(2, resistance = 40)))
        assertEquals(listOf(0 to 0f, 1 to -17f, 2 to -17f, 3 to -10f), t)
        assertEquals(emptyList<Pair<Int, Float>>(), rideTerrain(emptyList()))
    }

    @Test // RIDE-17
    fun terrainHeight_interpolatesAndClamps() {
        val t = workoutTerrain(spans(workout.segments)).map { it.first.toFloat() to it.second }
        assertEquals(-210f, terrainHeightAt(t, 30f), 0.001f)
        assertEquals(0f, terrainHeightAt(t, 120f), 0.001f)
        assertEquals(420f, terrainHeightAt(t, 999f), 0.001f)
        assertEquals(0f, terrainHeightAt(t, -1f), 0.001f)
    }

    @Test // RIDE-17
    fun terrainRange_hasMinimumHeight_andRoomBelow() {
        val flat = terrainRange(listOf(0 to 0f, 600 to 0f), 600)
        assertTrue(flat.endInclusive - flat.start >= 3000f)
        // More room under the terrain than above it, for slab labels.
        assertTrue(0f - flat.start > flat.endInclusive - 0f)
        val big = terrainRange(listOf(0 to 0f, 60 to -5000f, 120 to 9000f), 120)
        assertTrue(big.start < -5000f && big.endInclusive > 9000f)
    }

    @Test // RIDE-17
    fun rideTerrain_dropsCornersWithoutSlopeChange() {
        val steady = (0 until 100).map { RideSample(it, resistance = 40) }
        assertEquals(listOf(0 to 0f, 100 to 700f), rideTerrain(steady))
    }

    @Test // RIDE-17
    fun smoothTerrain_roundsCornersWithinNeighbors() {
        val corners = listOf(0 to 0f, 60 to 600f, 120 to 0f)
        val smooth = smoothTerrain(corners, 120)
        assertEquals(0f to 0f, smooth.first())
        assertEquals(120f to 0f, smooth.last())
        // The peak is rounded off below the sharp corner, and nothing overshoots.
        val peak = smooth.maxOf { it.second }
        assertTrue(peak < 600f && peak > 500f)
        assertTrue(smooth.all { it.second >= 0f })
        // Points stay in time order.
        assertEquals(smooth.map { it.first }.sorted(), smooth.map { it.first })
    }

    @Test // RIDE-17
    fun shortDuration_formats() {
        assertEquals("45 s", shortDuration(45))
        assertEquals("3 min", shortDuration(180))
        assertEquals("1:30", shortDuration(90))
    }

    @Test // RIDE-8
    fun spreadLabels_pushesOverlapsApartWithinBounds() {
        // Two labels 20 tall that both want y=50, in a 100-tall chart.
        val c = spreadLabels(listOf(50f, 50f), listOf(20f, 20f), 100f, 2f)
        assertTrue(abs(c[0] - c[1]) >= 22f)
        // Labels near the bottom are pulled back inside.
        val low = spreadLabels(listOf(99f, 99f), listOf(20f, 20f), 100f, 2f)
        assertTrue(low.all { it <= 90f && it >= 10f })
        // Labels that don't collide stay put.
        assertEquals(listOf(20f, 80f), spreadLabels(listOf(20f, 80f), listOf(10f, 10f), 100f, 2f))
    }

    @Test // RIDE-18
    fun lineRuns_splitsReadingsAndMissingStretches() {
        val samples = listOf(
            RideSample(0, heartRate = 120), RideSample(1, heartRate = 121),
            RideSample(2), RideSample(3),
            RideSample(4, heartRate = 125),
        )
        assertEquals(
            listOf(
                LineRun.Data(listOf(0 to 120, 1 to 121)),
                LineRun.Missing(2, 3),
                LineRun.Data(listOf(4 to 125)),
            ),
            lineRuns(samples) { it.heartRate },
        )
    }

    @Test // RIDE-18
    fun lineRuns_missingAtStartAndEnd_andNoDataAtAll() {
        val samples = listOf(RideSample(0), RideSample(1, powerW = 100), RideSample(2))
        assertEquals(
            listOf(LineRun.Missing(0, 0), LineRun.Data(listOf(1 to 100)), LineRun.Missing(2, 2)),
            lineRuns(samples) { it.powerW },
        )
        assertEquals(listOf(LineRun.Missing(0, 2)), lineRuns(samples) { it.heartRate })
        assertEquals(emptyList<LineRun>(), lineRuns(emptyList()) { it.heartRate })
    }

    @Test // RIDE-18
    fun lineRuns_jumpInPositionIsMissing() {
        val samples = listOf(RideSample(0, cadenceRpm = 80), RideSample(10, cadenceRpm = 85))
        assertEquals(
            listOf(LineRun.Data(listOf(0 to 80)), LineRun.Missing(0, 10), LineRun.Data(listOf(10 to 85))),
            lineRuns(samples) { it.cadenceRpm },
        )
    }

    @Test // RIDE-18
    fun chartRange_fitsDataAndTargets() {
        assertNull(chartRange(emptyList(), emptyList()))
        val r = chartRange(listOf(100, 150), listOf(210))!!
        assertTrue(r.first < 100 && r.last > 210)
        val flat = chartRange(listOf(2, 2), emptyList())!!
        assertTrue(flat.first >= 0 && flat.last - flat.first >= 10)
    }

    @Test // RIDE-18
    fun effortRange_startsAtZero_topIsTenPercentOverDataTargetsOrFloor() {
        assertEquals(0..200, effortRange(listOf(100, 150), emptyList(), 200))
        assertEquals(0..242, effortRange(listOf(100, 220), emptyList(), 200))
        // The program's highest target counts even before it's reached.
        assertEquals(0..66, effortRange(listOf(30), listOf(60, 45), 0))
        assertEquals(0..1, effortRange(emptyList(), emptyList(), 0))
    }

    @Test // HIST-1
    fun track_roundTripsSamples() {
        val samples = listOf(RideSample(0, 100, 80, 20, 120), RideSample(1, null, null, null, null))
        assertEquals(samples, RideTrack.of(workout.segments, samples).samples())
    }

    // --- Zones ---

    private val zoned = listOf(
        Segment(durationSec = 10, zone = 1),
        Segment(durationSec = 10, zone = 3),
        Segment(durationSec = 10),
    )

    @Test // RIDE-22
    fun summarize_timeInZones_andInTarget() {
        // Max 190: zone 1 is 95–113, zone 3 is 133–151.
        val samples = (0 until 30).map { t ->
            RideSample(t, heartRate = when {
                t < 10 -> 100 // zone 1, on target
                t < 15 -> 140 // zone 3, on target
                t < 20 -> 120 // zone 2, off target
                t < 25 -> null // no heart rate: neither
                else -> 160 // zone 4, no target
            })
        }
        val s = summarize("Z", 30, samples, null, zoned, maxHr = 190)
        assertEquals(listOf(10, 5, 5, 5, 0), s.zoneSec)
        assertEquals(190, s.zoneMaxHr)
        assertEquals(20, s.zoneTargetedSec)
        assertEquals(15, s.inTargetZoneSec)
    }

    @Test // RIDE-22
    fun summarize_noZonesWithoutMaxHrOrHeartRate() {
        val samples = listOf(RideSample(0, heartRate = 120))
        assertNull(summarize("Z", 1, samples, null, zoned, maxHr = null).zoneSec)
        assertNull(summarize("Z", 1, listOf(RideSample(0)), null, zoned, maxHr = 190).zoneSec)
        // A workout without zone targets has time in zones but no target figure.
        val free = summarize("Free ride", 1, samples, null, emptyList(), maxHr = 190)
        assertEquals(listOf(0, 1, 0, 0, 0), free.zoneSec)
        assertNull(free.zoneTargetedSec)
    }

    @Test // RIDE-21, RIDE-28
    fun zoneGauge_closenessAndTrack() {
        // Zone 3 at max 190 is 133–151 bpm.
        assertEquals(Closeness.Good, zoneGauge(3, 190, 140)?.closeness)
        assertEquals(Closeness.Near, zoneGauge(3, 190, 128)?.closeness)
        assertEquals(Closeness.Off, zoneGauge(3, 190, 127)?.closeness)
        assertEquals(Closeness.Near, zoneGauge(3, 190, 156)?.closeness)
        assertEquals(Closeness.Off, zoneGauge(3, 190, 157)?.closeness)
        // Zone 5 has no upper limit.
        assertEquals(Closeness.Good, zoneGauge(5, 190, 200)?.closeness)
        assertNull(zoneGauge(3, 190, null)?.closeness)
        assertNull(zoneGauge(3, null, 140))
        // The amber range plus the larger of the band's width (18) and 3 × margin (15) either side.
        val g = zoneGauge(3, 190, 140)!!
        assertEquals(110, g.trackStart)
        assertEquals(174, g.trackEnd)
    }

    @Test // RIDE-9, RIDE-28
    fun cadenceAndResistanceGauges() {
        assertEquals(Closeness.Good, cadenceGauge(85, 90).closeness)
        assertEquals(Closeness.Near, cadenceGauge(85, 75).closeness)
        assertEquals(Closeness.Off, cadenceGauge(85, 96).closeness)
        assertEquals(Closeness.Good, resistanceGauge(25, 23).closeness)
        assertEquals(Closeness.Near, resistanceGauge(25, 30).closeness)
        assertEquals(Closeness.Off, resistanceGauge(25, 19).closeness)
        // 80–90 green, 75–95 amber, then max(10, 15) either side.
        val c = cadenceGauge(85, null)
        assertEquals(60, c.trackStart)
        assertEquals(110, c.trackEnd)
    }

    @Test // RIDE-28
    fun gaugeTrackNeverBelowZero_andPinsLiveValues() {
        val r = resistanceGauge(2, 50)
        assertEquals(0, r.trackStart)
        assertEquals(1f, r.fraction(50))
        assertEquals(0f, r.fraction(-3))
        assertEquals(0.5f, Gauge(40, 60, 0, null).let { it.fraction(50) })
    }

    @Test // RIDE-21
    fun zoneSettles_forFirst45s_onlyWhenZoneChanges() {
        val w = Workout(segments = listOf(
            Segment(durationSec = 60, zone = 2), Segment(durationSec = 60, zone = 2), Segment(durationSec = 60, zone = 4),
        ))
        assertTrue(RideState(workout = w, segmentIndex = 0, segmentElapsedMs = 10_000).zoneSettling)
        assertEquals(false, RideState(workout = w, segmentIndex = 0, segmentElapsedMs = 45_000).zoneSettling)
        assertEquals(false, RideState(workout = w, segmentIndex = 1, segmentElapsedMs = 1_000).zoneSettling)
        assertTrue(RideState(workout = w, segmentIndex = 2, segmentElapsedMs = 44_999).zoneSettling)
    }

    @Test // RIDE-23
    fun terrainFromZones_whenNoResistance() {
        assertEquals(listOf(-4, 0, 5, 10, 16), (1..5).map(::zoneSlope))
        assertEquals(slope(50), segmentSlope(Segment(zone = 1, targetResistance = 50)))
        assertEquals(0, segmentSlope(Segment()))
        val t = workoutTerrain(spans(zoned))
        assertEquals(listOf(0 to 0f, 10 to -40f, 20 to 10f, 30 to 10f), t)
    }
}
