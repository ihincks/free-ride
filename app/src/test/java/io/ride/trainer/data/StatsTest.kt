package io.ride.trainer.data

import io.ride.trainer.ride.RideRecord
import io.ride.trainer.ride.RideSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale

/** The Stats tab. See specs/10-stats.md. */
class StatsTest {
    private val zone = ZoneId.of("America/Toronto")
    private val today = LocalDate.of(2026, 12, 20) // a Sunday

    private fun at(date: LocalDate, hour: Int = 18) = LocalDateTime.of(date, LocalTime.of(hour, 0)).atZone(zone).toInstant().toEpochMilli()

    private fun ride(
        id: String, date: LocalDate, sec: Int, hour: Int = 18,
        power: Int? = null, maxPower: Int? = null, cadence: Int? = null, hr: Int? = null, maxHr: Int? = null,
        kcal: Int? = null, zones: List<Int>? = null,
    ) = RideRecord(
        id = id, startedAt = at(date, hour),
        summary = RideSummary(
            workoutName = "W", durationSec = sec, avgPower = power, maxPower = maxPower, avgCadence = cadence,
            avgHeartRate = hr, maxHeartRate = maxHr, kcal = kcal, zoneSec = zones,
        ),
    )

    private fun d(m: Int, day: Int, y: Int = 2026) = LocalDate.of(y, m, day)

    @Test // STAT-1
    fun weekRunsMondayToSunday() {
        val s = statSpan(SpanKind.Week, 0, today)
        assertEquals(d(12, 14), s.start)
        assertEquals(d(12, 21), s.end)
        assertEquals("14–20 Dec 2026", s.label(Locale.US))
        val prev = statSpan(SpanKind.Week, -1, today)
        assertEquals(d(12, 7), prev.start)
        assertEquals("28 Dec 2026–3 Jan 2027", statSpan(SpanKind.Week, 2, today).label(Locale.US))
        assertEquals("30 Nov–6 Dec 2026", statSpan(SpanKind.Week, -2, today).label(Locale.US))
    }

    @Test // STAT-1
    fun monthAndYear() {
        val m = statSpan(SpanKind.Month, -1, today)
        assertEquals(d(11, 1), m.start)
        assertEquals(d(12, 1), m.end)
        assertEquals("November 2026", m.label(Locale.US))
        val y = statSpan(SpanKind.Year, -1, today)
        assertEquals(d(1, 1, 2025), y.start)
        assertEquals(d(1, 1, 2026), y.end)
        assertEquals("2025", y.label(Locale.US))
    }

    @Test // STAT-1
    fun threeMonthsEndWithThisMonthAndStepByThree() {
        val s = statSpan(SpanKind.ThreeMonths, 0, today)
        assertEquals(d(10, 1), s.start)
        assertEquals(d(1, 1, 2027), s.end)
        assertEquals("Oct–Dec 2026", s.label(Locale.US))
        val prev = statSpan(SpanKind.ThreeMonths, -1, today)
        assertEquals(d(7, 1), prev.start)
        assertEquals(d(10, 1), prev.end)
        assertEquals("Nov 2026–Jan 2027", statSpan(SpanKind.ThreeMonths, 0, d(1, 5, 2027)).label(Locale.US))
    }

    @Test // STAT-1
    fun allCoversEveryRide() {
        val s = statSpan(SpanKind.All, -3, today, listOf(d(3, 4, 2025), d(12, 1)))
        assertEquals(d(3, 4, 2025), s.start)
        assertEquals(today.plusDays(1), s.end)
        assertEquals("All time", s.label(Locale.US))
        assertTrue(d(1, 1, 2000) in s)
        assertEquals(today, statSpan(SpanKind.All, 0, today).start)
    }

    @Test // STAT-1
    fun rideBelongsToSpanByLocalStartDate() {
        val span = statSpan(SpanKind.Month, 0, today)
        // 23:00 on 30 Nov in Toronto is already 1 Dec in UTC: it belongs to November here.
        val late = ride("a", d(11, 30), 600, hour = 23)
        assertEquals(0, stats(listOf(late), span, zone).rides)
        assertEquals(1, stats(listOf(late), statSpan(SpanKind.Month, -1, today), zone).rides)
    }

    @Test // STAT-2
    fun totals() {
        val rides = listOf(
            ride("a", d(12, 1), 1800, power = 100, kcal = 200),
            ride("b", d(12, 1), 600, hour = 7, power = 200, kcal = 100),
            ride("c", d(12, 15), 3600, power = 150, kcal = 400),
            ride("old", d(11, 2), 9999, power = 999, kcal = 999),
        )
        val s = stats(rides, statSpan(SpanKind.Month, 0, today), zone)
        assertEquals(3, s.rides)
        assertEquals(2, s.daysRidden)
        assertEquals(6000, s.timeSec)
        assertEquals(Stat(700, 3), s.kcal)
        // 100×1800 + 200×600 + 150×3600 = 840000 J
        assertEquals(Stat(840, 3), s.workKj)
        assertEquals(3600, s.longestSec)
    }

    @Test // STAT-2
    fun formatTotals() {
        assertEquals("0 m", formatTotal(0))
        assertEquals("34 m", formatTotal(34 * 60 + 10))
        assertEquals("1 h 0 m", formatTotal(3599))
        assertEquals("12 h 34 m", formatTotal(12 * 3600 + 34 * 60))
    }

    @Test // STAT-3
    fun averagesWeightedByTimeAndHighestMaxes() {
        val rides = listOf(
            ride("a", d(12, 1), 3000, power = 100, maxPower = 300, cadence = 80, hr = 120, maxHr = 160),
            ride("b", d(12, 2), 1000, power = 200, maxPower = 250, cadence = 90, hr = 160, maxHr = 175),
        )
        val s = stats(rides, statSpan(SpanKind.Month, 0, today), zone)
        assertEquals(Stat(125, 2), s.avgPower)
        assertEquals(Stat(83, 2), s.avgCadence) // 82.5 rounds up
        assertEquals(Stat(130, 2), s.avgHeartRate)
        assertEquals(Stat(300, 2), s.maxPower)
        assertEquals(Stat(175, 2), s.maxHeartRate)
    }

    @Test // STAT-4
    fun zoneTimesAreSummed() {
        val rides = listOf(
            ride("a", d(12, 1), 600, zones = listOf(100, 200, 300, 0, 0)),
            ride("b", d(12, 2), 600, zones = listOf(0, 0, 100, 50, 10)),
            ride("c", d(12, 3), 600),
        )
        val s = stats(rides, statSpan(SpanKind.Month, 0, today), zone)
        assertEquals(listOf(100, 200, 400, 50, 10), s.zoneSec)
        assertEquals(2, s.zoneFrom)
        assertNull(stats(rides.drop(2), statSpan(SpanKind.Month, 0, today), zone).zoneSec)
    }

    @Test // STAT-5
    fun bucketsByDayForWeekAndMonth() {
        val rides = listOf(ride("a", d(12, 15), 600), ride("b", d(12, 15), 300, hour = 7), ride("c", d(12, 18), 900))
        val week = stats(rides, statSpan(SpanKind.Week, 0, today), zone).buckets
        assertEquals(7, week.size)
        assertEquals(listOf(0, 900, 0, 0, 900, 0, 0), week.map { it.sec })
        val month = stats(rides, statSpan(SpanKind.Month, 0, today), zone).buckets
        assertEquals(31, month.size)
        assertEquals(d(12, 1), month.first().start)
        assertEquals(900, month[14].sec)
    }

    @Test // STAT-5
    fun bucketsByWeekForThreeMonthsAndYear() {
        val rides = listOf(ride("a", d(10, 1), 600), ride("b", d(10, 4), 300), ride("c", d(10, 5), 900))
        val b = stats(rides, statSpan(SpanKind.ThreeMonths, 0, today), zone).buckets
        // 1 Oct 2026 is a Thursday: the first bucket is its week, from Monday 28 Sep.
        assertEquals(d(9, 28), b.first().start)
        assertEquals(d(12, 28), b.last().start)
        assertEquals(900, b[0].sec)
        assertEquals(900, b[1].sec)
        assertTrue(b.all { it.start.dayOfWeek == java.time.DayOfWeek.MONDAY })
        val year = stats(rides, statSpan(SpanKind.Year, 0, today), zone).buckets
        assertEquals(53, year.size) // weeks touching 2026, from Mon 29 Dec 2025
    }

    @Test // STAT-5
    fun bucketsByMonthForAll() {
        val rides = listOf(ride("a", d(10, 12), 600), ride("b", d(12, 3), 300))
        val span = statSpan(SpanKind.All, 0, today, listOf(d(10, 12), d(12, 3)))
        val b = stats(rides, span, zone).buckets
        assertEquals(listOf(d(10, 1), d(11, 1), d(12, 1)), b.map { it.start })
        assertEquals(listOf(600, 0, 300), b.map { it.sec })
    }

    @Test // STAT-6
    fun planDaysCountPastDaysAndDoneLaterOnes() {
        val w = Workout(name = "W", segments = listOf(Segment(durationSec = 600)))
        val run = PlanRun(
            planId = "p", planName = "P", start = "2026-12-01", until = "2027-01-01",
            days = listOf(
                PlanDay("2026-12-10", 1, w, rideIds = listOf("r1")), // past, done
                PlanDay("2026-12-12", 1, w), // past, missed
                PlanDay("2026-12-20", 2, w), // today, not done: not counted yet
                PlanDay("2026-12-22", 3, w, rideIds = listOf("r2")), // ridden ahead
                PlanDay("2026-12-24", 3, w), // future
                PlanDay("2026-11-20", 0, w), // another month
            ),
        )
        assertEquals(2 to 3, planDayCounts(listOf(run), statSpan(SpanKind.Month, 0, today), today))
        assertNull(planDayCounts(listOf(run), statSpan(SpanKind.Month, -2, today), today))
        assertEquals(2 to 4, planDayCounts(listOf(run), statSpan(SpanKind.All, 0, today), today))
    }

    @Test // STAT-7
    fun emptySpan() {
        val s = stats(listOf(ride("a", d(11, 2), 600)), statSpan(SpanKind.Month, 0, today), zone)
        assertEquals(0, s.rides)
        assertEquals(0, s.timeSec)
        assertEquals(Stat(null, 0), s.kcal)
        assertFalse(s.buckets.any { it.sec > 0 })
    }

    @Test // STAT-8
    fun valuesOnlyFromRidesThatHaveThem() {
        val rides = listOf(
            ride("a", d(12, 1), 1000, power = 100, kcal = 50),
            ride("b", d(12, 2), 3000, hr = 140),
        )
        val s = stats(rides, statSpan(SpanKind.Month, 0, today), zone)
        assertEquals(Stat(100, 1), s.avgPower)
        assertEquals(Stat(100, 1), s.workKj)
        assertEquals(Stat(50, 1), s.kcal)
        assertEquals(Stat(140, 1), s.avgHeartRate)
        assertEquals(Stat(null, 0), s.avgCadence)
        assertEquals(Stat(null, 0), s.maxPower)
    }
}
