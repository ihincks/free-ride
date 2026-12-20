package io.ride.trainer.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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

    @Test // HOME-3
    fun upcomingListsTheNextWorkoutsNotDone_skippingMissedAndDone() {
        val three = startRun(plan.copy(weeks = plan.weeks + plan.weeks), d("2027-01-04"))
        // Mon 4 A, Wed 6 B, Mon 11 A, Mon 18 A, Wed 20 B, Mon 25 A
        val today = d("2027-01-06")
        assertEquals(listOf("2027-01-06", "2027-01-11", "2027-01-18"), three.upcoming(today, 3).map { it.date })
        val doneToday = three.withRide("2027-01-06", "r1", 600)!!
        assertEquals(listOf("2027-01-11", "2027-01-18", "2027-01-20"), doneToday.upcoming(today, 3).map { it.date })
        assertEquals(listOf("2027-01-25"), three.upcoming(d("2027-01-21"), 3).map { it.date })
        assertTrue(three.upcoming(d("2027-01-26"), 3).isEmpty())
    }

    @Test // PLAN-5
    fun aRideCounts_onlyIfAtLeastHalfTheWorkout() {
        assertNull(run.withRide("2027-01-06", "r1", 299))
        val done = run.withRide("2027-01-06", "r1", 300)!!
        assertEquals(DayState.Done, done.days[0].state(d("2027-01-20")))
        assertNull(run.withRide("2027-01-07", "r1", 600)) // nothing scheduled that day
        val undone = done.withoutRide("r1")!!
        assertFalse(undone.days[0].done)
        assertNull(undone.withoutRide("r1"))
    }

    @Test // PLAN-6
    fun missedDaysCanStillBeRidden() {
        val late = run.withRide("2027-01-06", "r9", 600)!!
        assertTrue(late.days[0].done)
    }

    @Test // PLAN-7
    fun editingAppliesToDaysNotDone() {
        val done = run.withRide("2027-01-06", "r1", 600)!!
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

    // A week with three workouts: Mon A, Wed B, Fri C, started on Monday 2027-01-04.
    private val busy = Plan(id = "q", name = "Busy", weeks = listOf(PlanWeek("", days(0 to a, 2 to b, 4 to c)), PlanWeek("", days(0 to a))))
    private val busyRun = startRun(busy, d("2027-01-04"))

    @Test // PLAN-24
    fun aDayMovesWithinItsWeek_fromTodayOn() {
        val today = d("2027-01-05")
        assertEquals((5..10).map { d("2027-01-%02d".format(it)) }.filter { it != d("2027-01-06") }, busyRun.moveTargets("2027-01-06", today))
        val moved = busyRun.move("2027-01-06", d("2027-01-07"), today)!!
        val day = moved.day("2027-01-06")!!
        assertEquals("2027-01-07", day.date)
        assertEquals(0, day.week)
        assertEquals("B", day.workout.name)
        assertEquals(listOf("A", "B", "C", "A"), moved.days.map { it.workout.name })
        // Not into another week, not into the past, not onto its own date.
        assertNull(busyRun.move("2027-01-06", d("2027-01-11"), today))
        assertNull(busyRun.move("2027-01-06", d("2027-01-04"), today))
        assertNull(busyRun.move("2027-01-06", d("2027-01-06"), today))
    }

    @Test // PLAN-24
    fun aMovedDayCanGoBackToItsPlannedDay() {
        val today = d("2027-01-05")
        val back = busyRun.move("2027-01-06", d("2027-01-07"), today)!!.move("2027-01-06", d("2027-01-06"), today)!!
        assertFalse(back.day("2027-01-06")!!.moved)
    }

    @Test // PLAN-24, PLAN-6
    fun aMissedDayCanMoveWhileItsWeekLasts() {
        val today = d("2027-01-08")
        assertEquals(DayState.Missed, busyRun.day("2027-01-06")!!.state(today))
        val moved = busyRun.move("2027-01-06", d("2027-01-09"), today)!!
        assertEquals(DayState.Upcoming, moved.day("2027-01-06")!!.state(today))
        // Once the week is over, it can't.
        assertTrue(busyRun.moveTargets("2027-01-06", d("2027-01-11")).isEmpty())
    }

    @Test // PLAN-24
    fun doneDaysAndEndedPlansDontMove() {
        val today = d("2027-01-05")
        val done = busyRun.withRide("2027-01-06", "r1", 600)!!
        assertTrue(done.moveTargets("2027-01-06", today).isEmpty())
        val ended = busyRun.end(today)
        assertTrue(ended.moveTargets("2027-01-08", today).isEmpty())
    }

    @Test // PLAN-25
    fun twoWorkoutsOnADate_eachWithItsOwnState() {
        val today = d("2027-01-05")
        val fri = d("2027-01-08")
        val run = busyRun.move("2027-01-06", fri, today)!!
        assertEquals(listOf("B", "C"), run.daysOn(fri).map { it.workout.name }) // in the order planned
        assertNull(run.stateOn(d("2027-01-06"), today))
        assertEquals(DayState.Upcoming, run.stateOn(fri, today))
        assertEquals("B", run.next(d("2027-01-07"))!!.workout.name)

        val oneDone = run.withRide("2027-01-06", "r1", 600)!!
        assertTrue(oneDone.day("2027-01-06")!!.done)
        assertFalse(oneDone.day("2027-01-08")!!.done)
        assertEquals(DayState.Today, oneDone.stateOn(fri, fri))
        assertEquals("C", oneDone.next(fri)!!.workout.name)

        val bothDone = oneDone.withRide("2027-01-08", "r2", 1200)!!
        assertEquals(DayState.Done, bothDone.stateOn(fri, fri))
    }

    @Test // PLAN-26
    fun aMovedDayKnowsWhereItCameFrom() {
        val run = busyRun.move("2027-01-06", d("2027-01-07"), d("2027-01-05"))!!
        val day = run.day("2027-01-06")!!
        assertTrue(day.moved)
        assertEquals(d("2027-01-06"), day.plannedDate)
        assertFalse(run.day("2027-01-04")!!.moved)
    }

    @Test // PLAN-27
    fun editingPutsMovedDaysBack_doneOnesStay() {
        val today = d("2027-01-04")
        val run = busyRun.move("2027-01-06", d("2027-01-07"), today)!!
            .move("2027-01-08", d("2027-01-10"), today)!!
            .withRide("2027-01-08", "r1", 1200)!!
        assertTrue(run.hasMovedDays)
        val re = run.replan(busy)
        assertEquals("2027-01-06", re.day("2027-01-06")!!.date) // back where planned
        assertEquals("2027-01-10", re.day("2027-01-08")!!.date) // done: stays
        assertEquals(listOf("r1"), re.day("2027-01-08")!!.rideIds)
        assertEquals(4, re.days.size)
        assertFalse(re.hasMovedDays)
    }

    @Test // PLAN-28
    fun aRideCountsForItsDayAfterTheDayMoves() {
        val run = busyRun.move("2027-01-06", d("2027-01-07"), d("2027-01-05"))!!
        val done = run.withRide("2027-01-06", "r1", 600)!!
        assertTrue(done.day("2027-01-06")!!.done)
        assertNull(run.withRide("2027-01-07", "r1", 600)) // the new date isn't the day's key
    }

    @Test // PLAN-28
    fun recordsFromBeforeMovingStillWork() {
        val old = busyRun.copy(days = busyRun.days.map { it.copy(planned = null) })
        assertEquals("2027-01-06", old.day("2027-01-06")!!.key)
        assertTrue(old.withRide("2027-01-06", "r1", 600)!!.day("2027-01-06")!!.done)
        val moved = old.move("2027-01-06", d("2027-01-07"), d("2027-01-05"))!!
        assertEquals("2027-01-06", moved.day("2027-01-06")!!.key)
        assertEquals("2027-01-07", moved.day("2027-01-06")!!.date)
    }

    @Test // PLAN-12, PLAN-25, PLAN-26
    fun weekRowsFollowMoves_andShowSkippedDays() {
        val moved = busyRun.move("2027-01-04", d("2027-01-08"), d("2027-01-04"))!!
        val rows = weekRows(busy.weeks[0], 0, moved)
        assertEquals(listOf("B", "A", "C"), rows.map { it.workout.name })
        assertEquals(listOf(3, 5, 5), rows.map { it.weekday })
        // Without a run, the plan's own weekdays.
        assertEquals(listOf(1, 3, 5), weekRows(busy.weeks[0], 0, null).map { it.weekday })
        // A day before the start is listed with its date but no record (PLAN-4).
        val skipped = weekRows(plan.weeks[0], 0, run)
        assertEquals(listOf(d("2027-01-04"), d("2027-01-06")), skipped.map { it.date })
        assertNull(skipped[0].day)
        assertNotNull(skipped[1].day)
    }

    @Test // PLAN-1, PLAN-11
    fun planTotals() {
        assertEquals(3, plan.workoutCount)
        assertEquals(2, plan.perWeek)
        assertEquals(900, plan.avgWeekSec)
    }
}
