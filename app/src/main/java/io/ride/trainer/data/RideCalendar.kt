package io.ride.trainer.data

import io.ride.trainer.ride.RideRecord
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/**
 * HIST-12: the days of [month] laid out in weeks starting on [firstDay]. Cells before the 1st and
 * after the last day are null; the result's size is a multiple of 7.
 */
fun monthGrid(month: YearMonth, firstDay: DayOfWeek = DayOfWeek.MONDAY): List<LocalDate?> {
    val first = month.atDay(1)
    val lead = (first.dayOfWeek.value - firstDay.value + 7) % 7
    val days = (1..month.lengthOfMonth()).map { month.atDay(it) }
    val cells: List<LocalDate?> = List(lead) { null } + days
    val trail = (7 - cells.size % 7) % 7
    return cells + List(trail) { null }
}

/** HIST-12, HIST-13: rides grouped by the local date they started on, each day's rides oldest first. */
fun ridesByDay(rides: List<RideRecord>, zone: ZoneId): Map<LocalDate, List<RideRecord>> =
    rides.sortedBy { it.startedAt }
        .groupBy { Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate() }
