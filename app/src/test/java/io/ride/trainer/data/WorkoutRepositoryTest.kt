package io.ride.trainer.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Workout storage. See specs/04-workouts.md. */
class WorkoutRepositoryTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test // PROG-6, PROG-18
    fun firstLaunchSavesStartersWithZones() {
        val repo = WorkoutRepository(tmp.root)
        assertEquals(
            listOf(
                "Easy Spin 20", "Intervals 6×1", "Climb Pyramid", "Tempo 2×10",
                "Norwegian 4×4", "Tabata 2×8", "Rønnestad 30/15", "Sweet Spot 3×10", "Sprints 6×30", "Endurance 45",
            ),
            repo.workouts.value.map { it.name },
        )
        assertTrue(File(tmp.root, "workouts.json").exists())
        assertTrue(repo.workouts.value.all { w -> w.segments.all { it.zone != null } })
        val pyramid = repo.workouts.value.first { it.name == "Climb Pyramid" }
        assertEquals(listOf(1, 3, 3, 4, 3, 3, 1), pyramid.segments.map { it.zone })
    }

    @Test // PROG-17
    fun programsJsonIsMigrated_andKept() {
        val legacy = File(tmp.root, "programs.json")
        legacy.writeText(
            """{"version":1,"programs":[{"id":"p1","name":"Mine","segments":[
               {"id":"s1","name":"Go","durationSec":120,"targetResistance":40}]}]}"""
        )
        val repo = WorkoutRepository(tmp.root)
        val w = repo.workouts.value.single()
        assertEquals("Mine", w.name)
        assertEquals(40, w.segments.single().targetResistance)
        assertEquals(null, w.segments.single().zone)
        assertTrue(legacy.exists())
        assertTrue(File(tmp.root, "workouts.json").readText().contains("\"workouts\""))

        // workouts.json wins from now on.
        repo.save(w.copy(name = "Renamed"))
        assertEquals("Renamed", WorkoutRepository(tmp.root).workouts.value.single().name)
    }

    @Test // PROG-5
    fun brokenFileIsBackedUp() {
        File(tmp.root, "workouts.json").writeText("{ nope")
        val repo = WorkoutRepository(tmp.root)
        assertEquals(DefaultWorkouts.all().size, repo.workouts.value.size)
        assertEquals("{ nope", File(tmp.root, "workouts.broken.json").readText())
    }

    @Test // PROG-9
    fun duplicateHasNewIds() {
        val repo = WorkoutRepository(tmp.root)
        val first = repo.workouts.value.first()
        repo.duplicate(first.id)
        val copy = repo.workouts.value.last()
        assertEquals("${first.name} (copy)", copy.name)
        assertNotEquals(first.id, copy.id)
        assertTrue(copy.segments.map { it.id }.none { it in first.segments.map { s -> s.id } })
        assertEquals(first.segments.map { it.zone }, copy.segments.map { it.zone })
    }

    @Test // PROG-6, PROG-18
    fun restoreDoesNotTouchExistingStarters() {
        val repo = WorkoutRepository(tmp.root)
        val easy = repo.workouts.value.first { it.name == "Easy Spin 20" }
        repo.save(easy.copy(segments = easy.segments.map { it.copy(zone = null) }))
        repo.delete(repo.workouts.value.first { it.name == "Tempo 2×10" }.id)
        repo.restoreDefaults()
        assertTrue(repo.workouts.value.any { it.name == "Tempo 2×10" })
        assertTrue(repo.workouts.value.first { it.name == "Easy Spin 20" }.segments.all { it.zone == null })
    }

    @Test // PROG-21
    fun sportScienceStarters() {
        val all = DefaultWorkouts.all().associateBy { it.name }
        fun Workout.hard() = segments.filter { it.zone!! >= 4 }
        fun Workout.secs(name: String) = segments.filter { it.name.startsWith(name) }.map { it.durationSec }.distinct()

        // Every one starts and ends at zone 1.
        PROG21.forEach { n ->
            val w = all.getValue(n)
            assertEquals(1, w.segments.first().zone)
            assertEquals(1, w.segments.last().zone)
        }

        val nor = all.getValue("Norwegian 4×4")
        assertEquals(4, nor.hard().size)
        assertTrue(nor.hard().all { it.zone == 5 && it.durationSec == 240 })
        assertEquals(listOf(180), nor.secs("Active recovery"))
        assertTrue(nor.segments.filter { it.name == "Active recovery" }.all { it.zone == 2 })

        val tab = all.getValue("Tabata 2×8")
        assertEquals(16, tab.hard().size)
        assertEquals(listOf(20), tab.secs("All out"))
        assertEquals(listOf(10), tab.secs("Rest"))
        assertEquals(listOf(240), tab.secs("Between sets"))

        val ron = all.getValue("Rønnestad 30/15")
        assertEquals(39, ron.hard().size)
        assertTrue(ron.hard().all { it.zone == 5 && it.durationSec == 30 })
        assertEquals(listOf(15), ron.secs("Ease"))
        assertEquals(2, ron.segments.count { it.name == "Between sets" })

        val ss = all.getValue("Sweet Spot 3×10")
        assertEquals(3, ss.hard().size)
        assertTrue(ss.hard().all { it.zone == 4 && it.durationSec == 600 })

        val spr = all.getValue("Sprints 6×30")
        assertEquals(6, spr.hard().size)
        assertTrue(spr.hard().all { it.zone == 5 && it.durationSec == 30 })
        assertEquals(listOf(240), spr.secs("Recover"))

        val end = all.getValue("Endurance 45")
        assertEquals(45 * 60, end.totalSec)
        assertTrue(end.hard().isEmpty())
        val spins = end.segments.filter { it.name.startsWith("Spin-up") }
        assertEquals(5, spins.size)
        assertTrue(spins.all { it.zone == 2 && it.targetCadence == 110 && it.durationSec == 60 })
    }

    private companion object {
        val PROG21 = listOf("Norwegian 4×4", "Tabata 2×8", "Rønnestad 30/15", "Sweet Spot 3×10", "Sprints 6×30", "Endurance 45")
    }
}
