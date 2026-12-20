package io.ride.trainer.data

import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * PLAN-14 to PLAN-21: makes a training plan from a few answers. Deterministic: the same answers always give
 * the same weeks and workouts (only the ids differ).
 *
 * The principles (specs/08-plans.md, Background): mostly easy riding, three building weeks then an easier
 * one, hard days spaced out and stepping up, and easing off before a date.
 */
object PlanGenerator {

    private const val WARM_UP_MIN = 10
    private const val COOL_DOWN_MIN = 5
    private const val MIN_WORKOUT_MIN = 20
    private const val MAX_WORKOUT_MIN = 240
    /** PLAN-16: how much longer the long ride is than any other ride that week. */
    private const val LONG_RIDE_MARGIN_MIN = 15

    const val EASIER = "Easier week"
    const val BUILDING = "Building"
    const val EASE_OFF = "Ease off before the day"

    /** PLAN-17: the kinds of workout. */
    enum class Kind(val title: String) {
        Easy("Easy ride"), Long("Long ride"), Steady("Steady blocks"), Hard("Hard blocks"), Short("Short hard efforts");

        val hard: Boolean get() = this == Steady || this == Hard || this == Short
    }

    /** PLAN-19: number × minutes at each step. */
    private val steps = mapOf(
        Kind.Steady to listOf(2 to 10, 2 to 15, 3 to 12, 3 to 15, 2 to 20, 3 to 20),
        Kind.Hard to listOf(3 to 6, 3 to 8, 3 to 10, 4 to 10, 3 to 12, 2 to 20),
        Kind.Short to listOf(4 to 2, 5 to 2, 6 to 2, 5 to 3, 6 to 3, 5 to 4),
    )

    /** PLAN-17: recovery minutes after each block of [minutes]. */
    private fun recovery(kind: Kind, minutes: Int): Int = when (kind) {
        Kind.Steady -> 5
        Kind.Hard -> maxOf(3, minutes / 2)
        else -> minutes
    }

    private fun zone(kind: Kind): Int = when (kind) {
        Kind.Steady -> 3
        Kind.Hard -> 4
        Kind.Short -> 5
        else -> 2
    }

    /** PLAN-14: length limits. */
    val weekRange = 4..16
    val eventWeeksRange = 4..20
    val halfHourRange = 2..24
    val dayCountRange = 2..6

    /** PLAN-14: the answers are complete and in range. */
    fun valid(a: PlanAnswers): Boolean {
        if (a.weekdays.distinct().size !in dayCountRange || a.weekdays.any { it !in 1..7 }) return false
        if (a.halfHours !in halfHourRange) return false
        return if (a.goal == Goal.ForADate) {
            val e = a.eventDate ?: return false
            val days = e.toEpochDay() - a.startDate.toEpochDay()
            days in eventWeeksRange.first * 7L..eventWeeksRange.last * 7L
        } else a.weeks in weekRange
    }

    /** PLAN-14: "Get fitter · 8 weeks". */
    fun defaultName(a: PlanAnswers): String {
        val n = weekShapes(a).size
        return "${a.goal.title} · $n week${if (n == 1) "" else "s"}"
    }

    /** What a week is for, before workouts are chosen. */
    private data class WeekShape(
        val label: String,
        val sec: Int,
        val goal: Goal,
        val easier: Boolean,
        val easeOff: Boolean,
        /** Only these weekdays (1–7) can be ridden: a final short week before a date. */
        val allowed: Set<Int>? = null,
    )

    /** PLAN-15: each week's label and riding time. */
    private fun weekShapes(a: PlanAnswers): List<WeekShape> {
        val peak = a.halfHours * 1800
        return when (a.goal) {
            Goal.ForADate -> {
                val start = mondayOf(a.startDate)
                val event = a.eventDate ?: return emptyList()
                val full = ((mondayOf(event).toEpochDay() - start.toEpochDay()) / 7).toInt()
                val shortWeek = event.dayOfWeek != DayOfWeek.MONDAY
                val total = full + if (shortWeek) 1 else 0
                val easeOff = if (total >= 10) 2 else 1
                val before = total - easeOff
                val baseWeeks = (before * 0.4).toInt()
                val loads = loads(before, 0.70, 1.0)
                val shapes = (0 until before).map { i ->
                    val easier = isEasier(i)
                    WeekShape(
                        if (easier) EASIER else BUILDING, (loads[i] * peak).roundToInt(),
                        if (i < baseWeeks) Goal.Endurance else Goal.Fitter, easier, false,
                    )
                }.toMutableList()
                val fractions = if (easeOff == 2) listOf(0.6, 0.4) else listOf(0.6)
                fractions.forEachIndexed { k, f ->
                    val last = k == fractions.lastIndex
                    // The date's own week, if it isn't a Monday, only has the days before the date.
                    val allowed = if (last && shortWeek) (1 until event.dayOfWeek.value).toSet() else null
                    shapes += WeekShape(EASE_OFF, (f * peak).roundToInt(), Goal.Fitter, false, true, allowed)
                }
                shapes
            }
            else -> {
                val (from, top) = if (a.goal == Goal.EaseBackIn) 0.5 to 0.9 else 0.7 to 1.0
                loads(a.weeks, from, top).mapIndexed { i, f ->
                    val easier = isEasier(i)
                    WeekShape(if (easier) EASIER else BUILDING, (f * peak).roundToInt(), a.goal, easier, false)
                }
            }
        }
    }

    /** PLAN-15: blocks of four, the fourth easier. */
    private fun isEasier(i: Int) = i % 4 == 3

    /** PLAN-15: building weeks rise evenly from [from] to [top]; an easier week is 60% of the week before. */
    private fun loads(n: Int, from: Double, top: Double): List<Double> {
        val building = (0 until n).filterNot(::isEasier)
        val out = DoubleArray(n)
        building.forEachIndexed { k, i ->
            out[i] = if (building.size == 1) top else from + (top - from) * k / (building.size - 1)
        }
        for (i in 0 until n) if (isEasier(i)) out[i] = 0.6 * (if (i > 0) out[i - 1] else from)
        return out.toList()
    }

    /** One day's plan before it becomes a workout. */
    private data class DayPlan(val weekday: Int, val minutes: Int, val kind: Kind, val step: Int, val blocks: Int? = null)

    fun generate(a: PlanAnswers, name: String = defaultName(a)): Plan {
        val days = a.weekdays.distinct().sorted()
        val counters = mutableMapOf<Kind, Int>()
        var alternate = 0 // Get fitter: Hard blocks, then Short hard efforts, then Hard blocks…
        val weeks = weekShapes(a).mapIndexed { w, shape ->
            val riding = days.filter { shape.allowed == null || it in shape.allowed }
            var longDay = if (days.size >= 3) days.last().takeIf { it in riding } else null

            // PLAN-18: which kinds of hard day this week.
            val weekNumber = w + 1
            val hardKinds: List<Kind> = when {
                shape.easeOff -> listOf(Kind.Short)
                shape.easier -> if (normalHardCount(shape.goal, weekNumber, days.size) > 0) listOf(Kind.Steady) else emptyList()
                shape.goal == Goal.Endurance -> if (weekNumber >= 3) listOf(Kind.Steady) else emptyList()
                shape.goal == Goal.EaseBackIn -> when {
                    weekNumber < 3 -> emptyList()
                    weekNumber >= 5 && weekNumber % 2 == 1 -> listOf(Kind.Hard)
                    else -> listOf(Kind.Steady)
                }
                else -> List(if (days.size <= 3) 1 else 2) { if (alternate++ % 2 == 0) Kind.Hard else Kind.Short }
            }
            val hardDays = pickHardDays(riding.filter { it != longDay }, hardKinds.size)
            var lengths = split(shape.sec, days).filterKeys { it in riding }
            // PLAN-16: the long ride must stand out; if it can't, the day is an Easy ride.
            longDay?.let { l ->
                val longer = lengthenLongRide(lengths, l, hardDays.toSet())
                if (longer != null) lengths = longer else longDay = null
            }

            var plans = riding.map { d ->
                val i = hardDays.indexOf(d)
                val kind = when {
                    i >= 0 -> hardKinds[i]
                    d == longDay -> Kind.Long
                    else -> Kind.Easy
                }
                // PLAN-19: step up in building weeks only; easier weeks and easing off use the first step.
                val step = if (kind.hard && !shape.easier && !shape.easeOff) {
                    val n = counters.getOrDefault(kind, 0)
                    counters[kind] = n + 1
                    minOf(n, steps.getValue(kind).lastIndex)
                } else 0
                DayPlan(d, lengths.getValue(d), kind, step)
            }.map(::fit)
            plans = keepMostlyEasy(plans)

            PlanWeek(shape.label, (1..7).map { d -> plans.firstOrNull { it.weekday == d }?.let(::workout) })
        }
        return Plan(name = name, description = a.goal.blurb, weeks = weeks, answers = a)
    }

    private fun normalHardCount(goal: Goal, weekNumber: Int, dayCount: Int): Int = when (goal) {
        Goal.Endurance, Goal.EaseBackIn -> if (weekNumber >= 3) 1 else 0
        else -> if (dayCount <= 3) 1 else 2
    }

    /**
     * PLAN-16: splits [sec] across [days]. With three or more, the last gets 35% as the long ride. Each is
     * rounded to 5 minutes and kept within 30 minutes to 4 hours.
     */
    private fun split(sec: Int, days: List<Int>): Map<Int, Int> {
        val total = sec / 60.0
        val shares = if (days.size >= 3) {
            days.associateWith { if (it == days.last()) 0.35 else 0.65 / (days.size - 1) }
        } else days.associateWith { 1.0 / days.size }
        return shares.mapValues { (_, s) -> ((total * s / 5).roundToInt() * 5).coerceIn(MIN_WORKOUT_MIN, MAX_WORKOUT_MIN) }
    }

    /**
     * PLAN-16: takes 5 minutes at a time from the longest Easy ride (not [hard] days), down to the minimum, until
     * [long] is [LONG_RIDE_MARGIN_MIN] longer than every other ride. Null if it can't be.
     */
    private fun lengthenLongRide(lengths: Map<Int, Int>, long: Int, hard: Set<Int>): Map<Int, Int>? {
        val out = lengths.toMutableMap()
        while (out.getValue(long) < out.filterKeys { it != long }.values.max() + LONG_RIDE_MARGIN_MIN) {
            val from = out.filter { (d, m) -> d != long && d !in hard && m > MIN_WORKOUT_MIN }
                .maxByOrNull { it.value }?.key ?: return null
            if (out.getValue(long) + 5 > MAX_WORKOUT_MIN) return null
            out[from] = out.getValue(from) - 5
            out[long] = out.getValue(long) + 5
        }
        return out
    }

    /** PLAN-18: hard days, never on consecutive days if the riding days allow it, earliest first. */
    private fun pickHardDays(candidates: List<Int>, n: Int): List<Int> {
        val k = minOf(n, candidates.size)
        if (k == 0) return emptyList()
        val combos = combinations(candidates, k)
        return combos.firstOrNull { c -> c.zipWithNext().all { (x, y) -> y - x >= 2 } } ?: combos.first()
    }

    private fun combinations(items: List<Int>, k: Int): List<List<Int>> =
        if (k == 0) listOf(emptyList())
        else items.indices.flatMap { i -> combinations(items.drop(i + 1), k - 1).map { listOf(items[i]) + it } }

    /** Minutes of a hard day's set: blocks and the recoveries between them. */
    private fun setMinutes(kind: Kind, blocks: Int, minutes: Int) = blocks * minutes + (blocks - 1) * recovery(kind, minutes)

    /** PLAN-19: drops blocks until the set fits; with not even one, the day becomes an Easy ride. */
    private fun fit(p: DayPlan): DayPlan {
        if (!p.kind.hard) return p
        val (n, m) = steps.getValue(p.kind)[p.step]
        val room = p.minutes - WARM_UP_MIN - COOL_DOWN_MIN
        val blocks = (n downTo 1).firstOrNull { setMinutes(p.kind, it, m) <= room }
            ?: return p.copy(kind = Kind.Easy, blocks = null)
        return p.copy(blocks = blocks)
    }

    /** Minutes in zones 3–5. */
    private fun hardMinutes(p: DayPlan): Int =
        if (p.kind.hard) (p.blocks ?: 0) * steps.getValue(p.kind)[p.step].second else 0

    /** PLAN-20: at least 75% of the week in zones 1 and 2, taking blocks away from hard days until it is. */
    private fun keepMostlyEasy(days: List<DayPlan>): List<DayPlan> {
        var out = days
        while (true) {
            val total = out.sumOf { it.minutes }
            if (total == 0 || out.sumOf(::hardMinutes) <= total * 0.25) return out
            val worst = out.filter { it.kind.hard }.maxByOrNull(::hardMinutes) ?: return out
            out = out.map {
                if (it !== worst) it
                else if ((it.blocks ?: 0) > 1) it.copy(blocks = it.blocks!! - 1)
                else it.copy(kind = Kind.Easy, blocks = null)
            }
        }
    }

    /** "45 min", "1 h 30 min", "2 h". */
    fun hoursText(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h == 0 -> "$m min"
            m == 0 -> "$h h"
            else -> "$h h $m min"
        }
    }

    private fun seg(name: String, min: Int, zone: Int) = Segment(name = name, durationSec = min * 60, zone = zone)

    /** PLAN-17: the workout for one day. */
    private fun workout(p: DayPlan): Workout {
        val main = p.minutes - WARM_UP_MIN - COOL_DOWN_MIN
        val segments = mutableListOf(seg("Warm up", 5, 1), seg("Warm up", 5, 2))
        val name: String
        if (p.kind.hard) {
            val blocks = p.blocks ?: 1
            val m = steps.getValue(p.kind)[p.step].second
            val r = recovery(p.kind, m)
            val workName = when (p.kind) {
                Kind.Steady -> "Steady"
                Kind.Hard -> "Hard"
                else -> "Very hard"
            }
            repeat(blocks) { i ->
                segments += seg(workName, m, zone(p.kind))
                if (i < blocks - 1) segments += seg("Recover", r, 1)
            }
            val rest = main - setMinutes(p.kind, blocks, m)
            if (rest > 0) segments += seg("Easy", rest, 2)
            name = "${p.kind.title} $blocks×$m"
        } else {
            segments += seg("Easy", main, 2)
            name = "${p.kind.title} · ${hoursText(p.minutes)}"
        }
        segments += seg("Cool down", COOL_DOWN_MIN, 1)
        return Workout(name = name, segments = segments)
    }

    /** PLAN-22: the starter plans, made by the generator. Their start date only matters for a date goal. */
    fun starters(): List<Plan> {
        val start = LocalDate.of(2027, 1, 4).toString()
        return listOf(
            generate(PlanAnswers(Goal.Endurance, start, weeks = 8, weekdays = listOf(2, 4, 6), halfHours = 6),
                "Build endurance · 8 weeks"),
            generate(PlanAnswers(Goal.Fitter, start, weeks = 8, weekdays = listOf(2, 4, 6, 7), halfHours = 8),
                "Get fitter · 8 weeks"),
            generate(PlanAnswers(Goal.EaseBackIn, start, weeks = 4, weekdays = listOf(2, 4, 6), halfHours = 4),
                "Ease back in · 4 weeks"),
        )
    }
}
