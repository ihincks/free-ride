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
        assertEquals(listOf("Easy Spin 20", "Intervals 6×1", "Climb Pyramid", "Tempo 2×10"), repo.workouts.value.map { it.name })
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
        assertEquals(4, repo.workouts.value.size)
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
}
