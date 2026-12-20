package io.ride.trainer.data

import io.ride.trainer.ride.RideRecord
import io.ride.trainer.ride.RideSample
import io.ride.trainer.ride.RideSummary
import io.ride.trainer.ride.RideTrack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Saved rides. See specs/06-history.md. */
class RideHistoryTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun record(id: String, at: Long, sec: Int = 600) =
        RideRecord(id = id, startedAt = at, summary = RideSummary(workoutName = "P", durationSec = sec, avgPower = 140))

    private val track = RideTrack.of(listOf(Segment(durationSec = 60)), listOf(RideSample(0, 100, 80, 20, 120)))

    @Test // HIST-3
    fun addPersistsIndexAndTrack() {
        val dir = tmp.root
        RideHistory(dir).add(record("a", 1), track)
        assertTrue(File(dir, "history.json").exists())
        assertTrue(File(dir, "rides/a.json").exists())

        val reopened = RideHistory(dir)
        assertEquals(listOf("a"), reopened.rides.value.map { it.id })
        assertEquals(140, reopened.get("a")!!.summary.avgPower)
        assertEquals(track, reopened.track("a"))
    }

    @Test // HIST-7
    fun newestFirst() {
        val h = RideHistory(tmp.root)
        h.add(record("old", 1), track)
        h.add(record("new", 3), track)
        h.add(record("mid", 2), track)
        assertEquals(listOf("new", "mid", "old"), h.rides.value.map { it.id })
    }

    @Test // HIST-3
    fun unknownFieldsAreIgnored() {
        File(tmp.root, "history.json").writeText(
            """{"version":2,"extra":1,"rides":[{"id":"a","startedAt":5,"future":true,
               "summary":{"programName":"P","durationSec":60,"new":"x"}}]}"""
        )
        assertEquals("a", RideHistory(tmp.root).rides.value.single().id)
    }

    @Test // PROG-17, HIST-3
    fun storedFieldNamesAreUnchanged_soOldHistoryStillReads() {
        File(tmp.root, "history.json").writeText(
            """{"version":1,"rides":[{"id":"a","startedAt":5,"programId":"w1",
               "summary":{"programName":"Tempo","durationSec":60}}]}"""
        )
        val r = RideHistory(tmp.root).rides.value.single()
        assertEquals("w1", r.workoutId)
        assertEquals("Tempo", r.summary.workoutName)
        RideHistory(tmp.root).add(record("b", 9), track)
        val text = File(tmp.root, "history.json").readText()
        assertTrue(text.contains("\"programName\""))
        assertFalse(text.contains("workoutName"))
    }

    @Test // HIST-4
    fun brokenIndexIsBackedUp() {
        File(tmp.root, "history.json").writeText("{ not json")
        val h = RideHistory(tmp.root)
        assertTrue(h.rides.value.isEmpty())
        assertEquals("{ not json", File(tmp.root, "history.broken.json").readText())
    }

    @Test // HIST-4
    fun missingOrBrokenTrackIsNull() {
        val h = RideHistory(tmp.root)
        h.add(record("a", 1), track)
        File(tmp.root, "rides/a.json").writeText("garbage")
        assertNull(h.track("a"))
        assertNull(h.track("nope"))
    }

    @Test // HIST-5
    fun deleteRemovesEntryAndTrack() {
        val h = RideHistory(tmp.root)
        h.add(record("a", 1), track)
        h.delete("a")
        assertTrue(h.rides.value.isEmpty())
        assertFalse(File(tmp.root, "rides/a.json").exists())
        assertTrue(RideHistory(tmp.root).rides.value.isEmpty())
    }

    @Test // HIST-7
    fun recentTotals_lastSevenDays() {
        val day = 24L * 60 * 60 * 1000
        val now = 100 * day
        val rides = listOf(record("a", now - day, 600), record("b", now - 6 * day, 300), record("c", now - 8 * day, 900))
        assertEquals(2 to 900, recentTotals(rides, now))
    }
}
