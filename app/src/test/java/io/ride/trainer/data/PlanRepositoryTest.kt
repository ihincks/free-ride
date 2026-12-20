package io.ride.trainer.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.LocalDate

/** Plan storage and progress. See specs/08-plans.md. */
class PlanRepositoryTest {
    @get:Rule val tmp = TemporaryFolder()

    private val workout = Workout(name = "Easy", segments = listOf(Segment(durationSec = 1800, zone = 2)))
    private fun plan(id: String) = Plan(id = id, name = "Plan $id", weeks = listOf(
        PlanWeek(days = listOf(workout, null, workout, null, null, null, null)),
        PlanWeek(days = listOf(workout, null, null, null, null, null, null)),
    ))
    private val monday = LocalDate.parse("2027-01-04")

    @Test // PLAN-22, PLAN-10
    fun startersOnFirstLaunch_andPersisted() {
        val repo = PlanRepository(tmp.root, PlanGenerator::starters)
        assertEquals(listOf("Build endurance · 8 weeks", "Get fitter · 8 weeks", "Ease back in · 4 weeks"), repo.plans.value.map { it.name })
        assertTrue(File(tmp.root, "plans.json").exists())
        assertEquals(3, PlanRepository(tmp.root, { emptyList() }).plans.value.size)
    }

    @Test // PLAN-22
    fun restoreStartersAddsMissingOnly() {
        val repo = PlanRepository(tmp.root, PlanGenerator::starters)
        repo.delete(repo.plans.value.first().id, monday)
        repo.restoreStarters()
        assertEquals(3, repo.plans.value.size)
    }

    @Test // PLAN-4
    fun startingEndsTheOtherPlan() {
        val repo = PlanRepository(tmp.root)
        repo.save(plan("a"), monday)
        repo.save(plan("b"), monday)
        repo.start("a", monday, monday)
        repo.start("b", monday.plusDays(1), monday.plusDays(1))
        assertEquals("b", repo.active(monday.plusDays(1))!!.planId)
        val a = repo.runs.value.first { it.planId == "a" }
        assertEquals(monday.plusDays(1).toString(), a.endedOn)
        // PLAN-8: a's past day stays; its future ones go.
        assertEquals(listOf(monday.toString()), a.days.map { it.date })
    }

    @Test // PLAN-5, PLAN-10
    fun ridesCountAndUncount_andPersist() {
        val repo = PlanRepository(tmp.root)
        repo.save(plan("a"), monday)
        repo.start("a", monday, monday)
        val run = repo.active(monday)!!
        repo.onRideSaved(run.id, monday.toString(), "r1", 600) // too short
        assertEquals(false, repo.active(monday)!!.day(monday.toString())!!.done)
        repo.onRideSaved(run.id, monday.toString(), "r1", 900)
        assertTrue(PlanRepository(tmp.root).active(monday)!!.day(monday.toString())!!.done)
        repo.onRideDeleted("r1")
        assertEquals(false, repo.active(monday)!!.day(monday.toString())!!.done)
    }

    @Test // PLAN-24, PLAN-10
    fun movingADayIsSaved() {
        val repo = PlanRepository(tmp.root)
        repo.save(plan("a"), monday)
        repo.start("a", monday, monday)
        val wed = monday.plusDays(2)
        assertTrue(repo.moveDay(wed.toString(), monday.plusDays(3), monday))
        assertEquals(monday.plusDays(3).toString(), PlanRepository(tmp.root).active(monday)!!.day(wed.toString())!!.date)
        assertFalse(repo.moveDay(wed.toString(), monday.plusDays(7), monday)) // next week
    }

    @Test // PLAN-7
    fun editingTheActivePlanUpdatesItsDays() {
        val repo = PlanRepository(tmp.root)
        repo.save(plan("a"), monday)
        repo.start("a", monday, monday)
        val longer = workout.copy(name = "Longer")
        repo.save(plan("a").copy(weeks = listOf(PlanWeek(days = List(7) { if (it == 1) longer else null }))), monday)
        assertEquals(listOf("Longer"), repo.active(monday)!!.days.map { it.workout.name })
    }

    @Test // PLAN-12
    fun deletingTheActivePlanEndsIt() {
        val repo = PlanRepository(tmp.root)
        repo.save(plan("a"), monday)
        repo.start("a", monday, monday)
        repo.delete("a", monday.plusDays(1))
        assertNull(repo.active(monday.plusDays(1)))
        assertNull(repo.get("a"))
        assertNotNull(repo.runs.value.single().endedOn)
    }

    @Test // PLAN-2
    fun duplicateHasItsOwnWorkoutCopies() {
        val repo = PlanRepository(tmp.root)
        repo.save(plan("a"), monday)
        val copy = repo.duplicate("a")!!
        assertEquals("Plan a (copy)", copy.name)
        assertNotEquals(workout.id, copy.weeks[0].day(0)!!.id)
    }

    @Test // PLAN-10
    fun brokenFileIsBackedUp() {
        File(tmp.root, "plan-progress.json").writeText("nope")
        val repo = PlanRepository(tmp.root)
        assertTrue(repo.runs.value.isEmpty())
        assertEquals("nope", File(tmp.root, "plan-progress.broken.json").readText())
    }
}
