package io.ride.trainer.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Plan scheduling and day states. See specs/08-plans.md. */
class PlanTest {
    private fun w(name: String, min: Int) = Workout(name = name, segments = listOf(Segment(durationSec = min * 60, zone = 2)))
    private val a = w("A", 10)
    private val b = w("B", 10)
    private val c = w("C", 20)
    private fun days(vararg pairs: Pair<Int, Workout>) = (0 until 7).map { d -> pairs.firstOrNull { it.first == d }?.second }
    private val plan = Plan(id = "p", name = "Two weeks", weeks = listOf(
        PlanWeek("Building", days(0 to a, 2 to b)),
        PlanWeek("Easier week", days(0 to a)),
    ))
    private fun d(s: String) = LocalDate.parse(s)
    // 2027-01-04 is a Monday.
    private val run = startRun(plan, d("2027-01-06"))

    @Test // PLAN-4
    fun weekOneIsTheStartWeek_daysBeforeStartAreSkipped() {
        assertEquals(listOf("2027-01-06", "2027-01-11"), run.days.map { it.date })
        assertEquals(listOf("B", "A"), run.days.map { it.workout.name })
        assertEquals("2027-01-18", run.until)
        assertEquals(1, run.weekOf(d("2027-01-11")))
        assertNull(run.weekOf(d("2027-01-18")))
        assertEquals("Week 2 of 2 · Easier week", run.weekText(1))
    }

    @Test // PLAN-5
    fun dayStates() {
        val today = d("2027-01-08")
        assertEquals(DayState.Missed, run.days[0].state(today))
        assertEquals(DayState.Upcoming, run.days[1].state(today))
        assertEquals(DayState.Today, run.days[1].state(d("2027-01-11")))
        assertEquals(run.days[1], run.next(today))
    }

    @Test // PLAN-5
    fun aRideCounts_onlyIfAtLeastHalfTheWorkout() {
        assertNull(run.withRide(d("2027-01-06"), "r1", 299))
        val done = run.withRide(d("2027-01-06"), "r1", 300)!!
        assertEquals(DayState.Done, done.days[0].state(d("2027-01-20")))
        assertNull(run.withRide(d("2027-01-07"), "r1", 600)) // nothing scheduled that day
        val undone = done.withoutRide("r1")!!
        assertFalse(undone.days[0].done)
        assertNull(undone.withoutRide("r1"))
    }

    @Test // PLAN-6
    fun missedDaysCanStillBeRidden() {
        val late = run.withRide(d("2027-01-06"), "r9", 600)!!
        assertTrue(late.days[0].done)
    }

    @Test // PLAN-7
    fun editingAppliesToDaysNotDone() {
        val done = run.withRide(d("2027-01-06"), "r1", 600)!!
        val edited = plan.copy(name = "Edited", weeks = listOf(PlanWeek("", days(0 to c, 2 to c)), PlanWeek("", days(0 to c))))
        val re = done.replan(edited)
        assertEquals(listOf("B", "C"), re.days.map { it.workout.name })
        assertEquals(listOf("r1"), re.days[0].rideIds)
        assertEquals("Edited", re.planName)
    }

    @Test // PLAN-8
    fun endingKeepsPastDays() {
        val ended = run.end(d("2027-01-08"))
        assertEquals(listOf("2027-01-06"), ended.days.map { it.date })
        assertFalse(ended.active(d("2027-01-08")))
        assertFalse(ended.finished(d("2027-01-30")))
    }

    @Test // PLAN-9
    fun finishedAfterTheLastWeek() {
        assertTrue(run.active(d("2027-01-17")))
        assertFalse(run.active(d("2027-01-18")))
        assertTrue(run.finished(d("2027-01-18")))
    }

    @Test // PLAN-1, PLAN-11
    fun planTotals() {
        assertEquals(3, plan.workoutCount)
        assertEquals(2, plan.perWeek)
        assertEquals(900, plan.avgWeekSec)
    }
}
