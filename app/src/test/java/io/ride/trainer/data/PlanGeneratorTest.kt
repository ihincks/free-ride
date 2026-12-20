package io.ride.trainer.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The plan generator. See specs/08-plans.md, PLAN-14 to PLAN-21. */
class PlanGeneratorTest {
    private val start = "2027-01-04" // a Monday
    private val fitter = PlanAnswers(Goal.Fitter, start, weeks = 8, weekdays = listOf(2, 4, 6, 7), halfHours = 8)

    private fun hardSec(w: Workout) = w.segments.filter { (it.zone ?: 0) >= 3 }.sumOf { it.durationSec }
    private fun Plan.stripIds() = weeks.map { wk -> wk.label to wk.days.map { it?.copy(id = "")?.copy(segments = it.segments.map { s -> s.copy(id = "") }) } }

    @Test // PLAN-15
    fun threeBuildingWeeksThenAnEasierOne() {
        val p = PlanGenerator.generate(fitter)
        assertEquals(
            listOf("Building", "Building", "Building", "Easier week", "Building", "Building", "Building", "Easier week"),
            p.weeks.map { it.label },
        )
        val totals = p.weeks.map { it.totalSec }
        assertTrue(totals[1] >= totals[0])
        assertTrue(totals[3] < totals[2])
        assertTrue(totals[6] > totals[0])
    }

    @Test // PLAN-16, PLAN-17, PLAN-18, PLAN-19
    fun firstWeekOfGetFitter() {
        val week = PlanGenerator.generate(fitter).weeks[0]
        // 70% of 4 h = 168 min: the Sunday long ride gets 35% (60 min), the others 35 min each.
        assertEquals(
            listOf(null, "Hard blocks 2×6", null, "Short hard efforts 4×2", null, "Easy ride · 35 min", "Long ride · 1 h"),
            week.days.map { it?.name },
        )
        val hard = week.day(1)!!
        assertEquals(35 * 60, hard.totalSec)
        assertEquals(listOf("Warm up", "Warm up", "Hard", "Recover", "Hard", "Easy", "Cool down"), hard.segments.map { it.name })
        assertEquals(listOf(1, 2, 4, 1, 4, 2, 1), hard.segments.map { it.zone })
        assertTrue(hard.segments.all { it.targetResistance == null && it.targetCadence == null })
    }

    @Test // PLAN-16
    fun longRideIsClearlyLonger_takingTimeFromEasyRides() {
        // Ease back in starts at 50%: 90 min over three days splits 30/30/30 before the long ride is lengthened.
        val week = PlanGenerator.generate(PlanAnswers(Goal.EaseBackIn, start, weeks = 4, weekdays = listOf(2, 4, 6), halfHours = 6)).weeks[0]
        assertEquals(listOf(null, "Easy ride · 25 min", null, "Easy ride · 25 min", null, "Long ride · 40 min", null), week.days.map { it?.name })
        assertEquals(90 * 60, week.totalSec)
    }

    @Test // PLAN-16
    fun tooLittleTimeForALongRide_allEasyAtTheMinimum() {
        // 70% of 1 h is 42 min: every ride is at the 20-minute minimum, so none can be the long ride.
        val week = PlanGenerator.generate(PlanAnswers(Goal.Endurance, start, weeks = 4, weekdays = listOf(2, 4, 6), halfHours = 2)).weeks[0]
        assertEquals(List(3) { "Easy ride · 20 min" }, week.workouts.map { it.name })
    }

    @Test // PLAN-16
    fun longRideNeverTakesFromHardDays() {
        PlanGenerator.generate(fitter).weeks.forEach { week ->
            val long = week.workouts.firstOrNull { it.name.startsWith("Long ride") } ?: return@forEach
            week.workouts.filter { it !== long }.forEach { assertTrue(long.totalSec >= it.totalSec + 15 * 60) }
        }
    }

    @Test // PLAN-18
    fun hardDaysAreSpacedOut_andNeverTheLongRide() {
        PlanGenerator.generate(fitter).weeks.forEach { week ->
            val hardDays = (0 until 7).filter { d -> week.day(d)?.let { hardSec(it) > 0 } == true }
            assertFalse(6 in hardDays)
            assertTrue(hardDays.zipWithNext().all { (a, b) -> b - a >= 2 })
        }
    }

    @Test // PLAN-18
    fun easierWeeksKeepOneSteadyDay() {
        val easier = PlanGenerator.generate(fitter).weeks[3]
        val hard = easier.workouts.filter { hardSec(it) > 0 }
        assertEquals(1, hard.size)
        assertTrue(hard.single().name.startsWith("Steady blocks"))
    }

    @Test // PLAN-19
    fun intervalsStepUp() {
        val p = PlanGenerator.generate(fitter.copy(halfHours = 24))
        val hardBlocks = p.weeks.flatMap { it.workouts }.filter { it.name.startsWith("Hard blocks") }.map { it.name }
        assertEquals("Hard blocks 3×6", hardBlocks.first())
        assertEquals("Hard blocks 3×8", hardBlocks[1])
    }

    @Test // PLAN-20
    fun everyWeekIsMostlyEasy() {
        for (a in listOf(fitter, fitter.copy(halfHours = 3), fitter.copy(weekdays = listOf(1, 2, 3, 4, 5, 6)))) {
            PlanGenerator.generate(a).weeks.forEach { week ->
                assertTrue(week.workouts.sumOf(::hardSec) * 4 <= week.totalSec)
            }
        }
    }

    @Test // PLAN-21
    fun deterministic() {
        assertEquals(PlanGenerator.generate(fitter).stripIds(), PlanGenerator.generate(fitter).stripIds())
    }

    @Test // PLAN-18
    fun easeBackIn_easyThenSteady() {
        val p = PlanGenerator.generate(PlanAnswers(Goal.EaseBackIn, start, weeks = 6, weekdays = listOf(2, 4, 6), halfHours = 4))
        assertEquals(0, p.weeks[0].workouts.sumOf(::hardSec))
        assertEquals(0, p.weeks[1].workouts.sumOf(::hardSec))
        assertTrue(p.weeks[2].workouts.any { it.name.startsWith("Steady blocks") })
        assertTrue(p.weeks[4].workouts.any { it.name.startsWith("Hard blocks") })
    }

    @Test // PLAN-18
    fun buildEndurance_steadyFromWeekThree() {
        val p = PlanGenerator.generate(PlanAnswers(Goal.Endurance, start, weeks = 8, weekdays = listOf(2, 4, 6), halfHours = 6))
        assertEquals(0, p.weeks[1].workouts.sumOf(::hardSec))
        assertEquals(1, p.weeks[2].workouts.count { hardSec(it) > 0 })
        assertTrue(p.weeks.flatMap { it.workouts }.none { it.segments.any { s -> (s.zone ?: 0) >= 4 } })
    }

    @Test // PLAN-14, PLAN-15
    fun forADate_easesOffAndStopsBeforeTheDate() {
        // Saturday 6 March: 8 full weeks, then the days of that week before the Saturday.
        val a = PlanAnswers(Goal.ForADate, start, event = "2027-03-06", weekdays = listOf(2, 4, 6), halfHours = 6)
        val p = PlanGenerator.generate(a)
        assertEquals(9, p.weeks.size)
        assertEquals("Get ready for a date · 9 weeks", p.name)
        val last = p.weeks.last()
        assertEquals(PlanGenerator.EASE_OFF, last.label)
        assertNull(last.day(5)) // the Saturday itself
        assertTrue(last.day(1)!!.name.startsWith("Short hard efforts"))
        assertTrue(last.totalSec < p.weeks[6].totalSec)
        // Base first, then harder work.
        assertTrue(p.weeks[0].workouts.none { it.segments.any { s -> (s.zone ?: 0) >= 4 } })
        assertTrue(p.weeks[5].workouts.any { it.segments.any { s -> (s.zone ?: 0) >= 4 } })
    }

    @Test // PLAN-14
    fun validation() {
        assertTrue(PlanGenerator.valid(fitter))
        assertFalse(PlanGenerator.valid(fitter.copy(weekdays = listOf(2))))
        assertFalse(PlanGenerator.valid(fitter.copy(halfHours = 1)))
        assertFalse(PlanGenerator.valid(fitter.copy(weeks = 3)))
        assertFalse(PlanGenerator.valid(PlanAnswers(Goal.ForADate, start, event = "2027-01-25")))
        assertFalse(PlanGenerator.valid(PlanAnswers(Goal.ForADate, start, event = null)))
    }

    @Test // PLAN-3
    fun keepsItsAnswers() {
        assertEquals(fitter, PlanGenerator.generate(fitter).answers)
    }
}
