package io.ride.trainer.data

import io.ride.trainer.ride.RideRecord
import io.ride.trainer.ride.RideSummary
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/** STAT-1: the kinds of span the Stats tab can show, in toggle order. */
enum class SpanKind(val label: String) { Week("Week"), Month("Month"), ThreeMonths("3 months"), Year("Year"), All("All") }

/** STAT-1: the dates [start] (inclusive) to [end] (exclusive). For [SpanKind.All] they bound the rides, and every date counts. */
data class StatSpan(val kind: SpanKind, val start: LocalDate, val end: LocalDate) {
    operator fun contains(date: LocalDate): Boolean = kind == SpanKind.All || (!date.isBefore(start) && date.isBefore(end))

    /** STAT-1: the header text, with month names as [locale] writes them. */
    fun label(locale: Locale = Locale.getDefault()): String {
        fun f(pattern: String, d: LocalDate) = DateTimeFormatter.ofPattern(pattern, locale).format(d)
        val last = end.minusDays(1)
        return when (kind) {
            SpanKind.Week -> when {
                start.month == last.month && start.year == last.year -> "${start.dayOfMonth}–${f("d MMM yyyy", last)}"
                start.year == last.year -> "${f("d MMM", start)}–${f("d MMM yyyy", last)}"
                else -> "${f("d MMM yyyy", start)}–${f("d MMM yyyy", last)}"
            }
            SpanKind.Month -> f("MMMM yyyy", start)
            SpanKind.ThreeMonths ->
                if (start.year == last.year) "${f("MMM", start)}–${f("MMM yyyy", last)}"
                else "${f("MMM yyyy", start)}–${f("MMM yyyy", last)}"
            SpanKind.Year -> start.year.toString()
            SpanKind.All -> "All time"
        }
    }
}

/**
 * STAT-1: the span of [kind] [offset] steps from the one containing [today] (0 is the current span, -1 the one
 * before). For All, [rideDates] bound it; [offset] is ignored.
 */
fun statSpan(kind: SpanKind, offset: Int, today: LocalDate, rideDates: Collection<LocalDate> = emptyList()): StatSpan =
    when (kind) {
        SpanKind.Week -> mondayOf(today).plusWeeks(offset.toLong()).let { StatSpan(kind, it, it.plusWeeks(1)) }
        SpanKind.Month -> YearMonth.from(today).plusMonths(offset.toLong()).let {
            StatSpan(kind, it.atDay(1), it.plusMonths(1).atDay(1))
        }
        SpanKind.ThreeMonths -> YearMonth.from(today).plusMonths(3L * offset).let {
            StatSpan(kind, it.minusMonths(2).atDay(1), it.plusMonths(1).atDay(1))
        }
        SpanKind.Year -> LocalDate.of(today.year + offset, 1, 1).let { StatSpan(kind, it, it.plusYears(1)) }
        SpanKind.All -> {
            val first = rideDates.minByOrNull { it.toEpochDay() }?.takeIf { it.isBefore(today) } ?: today
            val last = rideDates.maxByOrNull { it.toEpochDay() }?.takeIf { it.isAfter(today) } ?: today
            StatSpan(kind, first, last.plusDays(1))
        }
    }

/** STAT-8: a total or average, and how many rides it's from. [value] is null if no ride has it. */
data class Stat(val value: Int?, val from: Int)

/** STAT-5: one bar of the activity chart, starting on [start]. */
data class Bucket(val start: LocalDate, val sec: Int)

/** STAT-2 to STAT-5 for one span. */
data class StatsSummary(
    val rides: Int,
    val daysRidden: Int,
    val timeSec: Int,
    val kcal: Stat,
    val workKj: Stat,
    val longestSec: Int,
    val avgPower: Stat,
    val avgCadence: Stat,
    val avgHeartRate: Stat,
    val maxPower: Stat,
    val maxHeartRate: Stat,
    /** STAT-4: summed time in each zone, or null if no ride has zone times. */
    val zoneSec: List<Int>?,
    val zoneFrom: Int,
    val buckets: List<Bucket>,
)

/** STAT-2 to STAT-5: [rides] that started in [span], in [zone]. */
fun stats(rides: List<RideRecord>, span: StatSpan, zone: ZoneId): StatsSummary {
    val dated = rides.map { it to Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate() }.filter { it.second in span }
    val inSpan = dated.map { it.first }
    val summaries = inSpan.map { it.summary }

    fun total(value: (RideSummary) -> Int?): Stat {
        val vs = summaries.mapNotNull(value)
        return Stat(vs.takeIf { it.isNotEmpty() }?.sum(), vs.size)
    }
    fun highest(value: (RideSummary) -> Int?): Stat {
        val vs = summaries.mapNotNull(value)
        return Stat(vs.maxOrNull(), vs.size)
    }
    // STAT-3: weighted by ridden time.
    fun average(value: (RideSummary) -> Int?): Stat {
        val with = summaries.filter { value(it) != null }
        val sec = with.sumOf { it.durationSec.toLong() }
        val avg = if (sec > 0) (with.sumOf { value(it)!!.toLong() * it.durationSec }.toDouble() / sec).roundToInt() else null
        return Stat(avg, with.size)
    }

    val withPower = summaries.filter { it.avgPower != null }
    val work = Stat(
        withPower.takeIf { it.isNotEmpty() }?.let { s -> (s.sumOf { it.avgPower!!.toLong() * it.durationSec } / 1000.0).roundToInt() },
        withPower.size,
    )
    val zoned = summaries.mapNotNull { it.zoneSec }
    val zoneSec = zoned.takeIf { it.isNotEmpty() }?.let { zs -> List(Zones.COUNT) { i -> zs.sumOf { it.getOrElse(i) { 0 } } } }

    return StatsSummary(
        rides = inSpan.size,
        daysRidden = dated.map { it.second }.distinct().size,
        timeSec = summaries.sumOf { it.durationSec },
        kcal = total { it.kcal },
        workKj = work,
        longestSec = summaries.maxOfOrNull { it.durationSec } ?: 0,
        avgPower = average { it.avgPower },
        avgCadence = average { it.avgCadence },
        avgHeartRate = average { it.avgHeartRate },
        maxPower = highest { it.maxPower },
        maxHeartRate = highest { it.maxHeartRate },
        zoneSec = zoneSec,
        zoneFrom = zoned.size,
        buckets = buckets(span, dated.map { it.second to it.first.summary.durationSec }),
    )
}

/** STAT-5: by day for Week and Month, by week (from Monday) for 3 months and Year, by month for All. */
private fun buckets(span: StatSpan, rides: List<Pair<LocalDate, Int>>): List<Bucket> {
    val (keyOf, step) = when (span.kind) {
        SpanKind.Week, SpanKind.Month -> Pair<(LocalDate) -> LocalDate, (LocalDate) -> LocalDate>({ it }, { it.plusDays(1) })
        SpanKind.ThreeMonths, SpanKind.Year -> Pair<(LocalDate) -> LocalDate, (LocalDate) -> LocalDate>(::mondayOf, { it.plusWeeks(1) })
        SpanKind.All -> Pair<(LocalDate) -> LocalDate, (LocalDate) -> LocalDate>({ it.withDayOfMonth(1) }, { it.plusMonths(1) })
    }
    val sums = rides.groupBy({ keyOf(it.first) }, { it.second }).mapValues { it.value.sum() }
    val out = mutableListOf<Bucket>()
    var d = keyOf(span.start)
    while (d.isBefore(span.end)) {
        out += Bucket(d, sums[d] ?: 0)
        d = step(d)
    }
    return out
}

/**
 * STAT-6: (done, counted) plan days dated in [span] across [runs]. Days before [today] count, and later ones once
 * done (riding ahead). Null if none count.
 */
fun planDayCounts(runs: List<PlanRun>, span: StatSpan, today: LocalDate): Pair<Int, Int>? {
    val counted = runs.flatMap { it.days }.filter { it.localDate in span && (it.done || it.localDate.isBefore(today)) }
    return if (counted.isEmpty()) null else counted.count { it.done } to counted.size
}

/** STAT-2: "12 h 34 m", or "34 m" under an hour. */
fun formatTotal(totalSec: Int): String {
    val min = (totalSec.coerceAtLeast(0) + 30) / 60
    return if (min >= 60) "${min / 60} h ${min % 60} m" else "$min m"
}
