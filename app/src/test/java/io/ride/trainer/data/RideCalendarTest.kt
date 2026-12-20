package io.ride.trainer.data

import io.ride.trainer.ride.RideRecord
import io.ride.trainer.ride.RideSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset

/** History calendar. See specs/06-history.md. */
class RideCalendarTest {
    @Test // HIST-12
    fun gridStartsOnMonday() {
        // 1 December 2026 is a Tuesday: one blank cell, then the 1st.
        val grid = monthGrid(YearMonth.of(2026, 12))
        assertNull(grid[0])
        assertEquals(LocalDate.of(2026, 12, 1), grid[1])
        assertEquals(0, grid.size % 7)
        assertEquals(31, grid.count { it != null })
        assertEquals(LocalDate.of(2026, 12, 31), grid.last { it != null })
    }

    @Test // HIST-12
    fun monthStartingOnMondayHasNoLeadingBlanks() {
        // February 2027 starts on a Monday and has 28 days: exactly four full weeks.
        val grid = monthGrid(YearMonth.of(2027, 2))
        assertEquals(LocalDate.of(2027, 2, 1), grid[0])
        assertEquals(28, grid.size)
    }

    @Test // HIST-12
    fun monthStartingOnSundayHasSixLeadingBlanks() {
        // November 2026 starts on a Sunday.
        val grid = monthGrid(YearMonth.of(2026, 11))
        assertEquals(List(6) { null }, grid.take(6))
        assertEquals(LocalDate.of(2026, 11, 1), grid[6])
    }

    private fun at(zone: ZoneId, y: Int, m: Int, d: Int, h: Int, id: String) =
        RideRecord(
            id = id,
            startedAt = LocalDateTime.of(y, m, d, h, 0).atZone(zone).toInstant().toEpochMilli(),
            summary = RideSummary(programName = "P", durationSec = 600),
        )

    @Test // HIST-12, HIST-13
    fun ridesGroupedByLocalDayOldestFirst() {
        val zone = ZoneId.of("America/Toronto")
        val late = at(zone, 2026, 12, 3, 23, "late")
        val early = at(zone, 2026, 12, 3, 7, "early")
        val other = at(zone, 2026, 12, 5, 12, "other")
        val byDay = ridesByDay(listOf(late, other, early), zone) // newest-first-ish input order
        assertEquals(listOf("early", "late"), byDay[LocalDate.of(2026, 12, 3)]!!.map { it.id })
        assertEquals(listOf("other"), byDay[LocalDate.of(2026, 12, 5)]!!.map { it.id })
        assertNull(byDay[LocalDate.of(2026, 12, 4)])
    }

    @Test // HIST-12
    fun dayUsesPhoneTimeZone() {
        // 23:00 in Toronto on 3 December is 04:00 UTC on 4 December.
        val ride = at(ZoneId.of("America/Toronto"), 2026, 12, 3, 23, "r")
        assertEquals(setOf(LocalDate.of(2026, 12, 3)), ridesByDay(listOf(ride), ZoneId.of("America/Toronto")).keys)
        assertEquals(setOf(LocalDate.of(2026, 12, 4)), ridesByDay(listOf(ride), ZoneOffset.UTC).keys)
    }
}
