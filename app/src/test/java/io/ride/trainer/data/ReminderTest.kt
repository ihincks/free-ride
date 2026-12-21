package io.ride.trainer.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

/** The morning reminder's text and timing. See specs/08-plans.md, PLAN-30 to PLAN-33. */
class ReminderTest {
    private fun w(name: String, min: Int) = Workout(name = name, segments = listOf(Segment(durationSec = min * 60, zone = 2)))
    private fun days(vararg pairs: Pair<Int, Workout>) = (0 until 7).map { d -> pairs.firstOrNull { it.first == d }?.second }
    private val plan = Plan(id = "p", name = "Two weeks", weeks = listOf(
        PlanWeek("Building", days(0 to w("Tempo", 45), 2 to w("Easy ride", 30))),
        PlanWeek("", days(0 to w("Long ride", 90))),
    ))
    private fun d(s: String) = LocalDate.parse(s)
    // 2027-01-04 is a Monday.
    private val run = startRun(plan, d("2027-01-04"))

    @Test // PLAN-31
    fun oneWorkout_namesItWithLengthAndWeek() {
        val r = reminderFor(run, d("2027-01-04"))!!
        assertEquals("Today: Tempo", r.title)
        assertEquals("45 min · Week 1 of 2 · Building", r.text)
        assertEquals(run.id, r.runId)
        assertEquals("2027-01-04", r.single)
        // No week label: just the week.
        assertEquals("1 h 30 min · Week 2 of 2", reminderFor(run, d("2027-01-11"))!!.text)
    }

    @Test // PLAN-31
    fun noReminder_onRestDays_whenDone_orWithoutAnActivePlan() {
        assertNull(reminderFor(run, d("2027-01-05")))
        assertNull(reminderFor(run.withRide("2027-01-04", "r1", 45 * 60), d("2027-01-04")))
        assertNull(reminderFor(null, d("2027-01-04")))
        assertNull(reminderFor(run.end(d("2027-01-03")), d("2027-01-04")))
    }

    @Test // PLAN-31, PLAN-25
    fun severalWorkouts_oneReminderListingThem() {
        val moved = run.move("2027-01-06", d("2027-01-04"), d("2027-01-04"))!!
        val r = reminderFor(moved, d("2027-01-04"))!!
        assertEquals("Today: 2 workouts", r.title)
        assertEquals("Tempo 45 min, Easy ride 30 min", r.text)
        assertNull(r.single)
        // Once one is done, the other is reminded of alone.
        val oneDone = moved.withRide("2027-01-04", "r1", 45 * 60)!!
        assertEquals("Today: Easy ride", reminderFor(oneDone, d("2027-01-04"))!!.title)
    }

    @Test // PLAN-31, PLAN-24
    fun aDayMovedOffToday_isNotReminded_andMissedDaysNever() {
        val moved = run.move("2027-01-04", d("2027-01-05"), d("2027-01-04"))!!
        assertNull(reminderFor(moved, d("2027-01-04")))
        assertEquals("Today: Tempo", reminderFor(moved, d("2027-01-05"))!!.title)
        // Monday's Tempo is missed by Tuesday; Tuesday has nothing else.
        assertNull(reminderFor(run, d("2027-01-05")))
    }

    @Test // PLAN-33
    fun nextReminder_laterTodayOrTomorrow_neverMadeUp() {
        val at = { s: String -> LocalDateTime.parse(s) }
        assertEquals(at("2027-01-04T07:00"), nextReminderAt(at("2027-01-04T06:30"), DEFAULT_REMINDER_MINUTES))
        assertEquals(at("2027-01-05T07:00"), nextReminderAt(at("2027-01-04T07:00"), DEFAULT_REMINDER_MINUTES))
        assertEquals(at("2027-01-05T07:00"), nextReminderAt(at("2027-01-04T09:15"), DEFAULT_REMINDER_MINUTES))
        assertEquals(at("2027-01-04T21:45"), nextReminderAt(at("2027-01-04T09:15"), 21 * 60 + 45))
    }
}
