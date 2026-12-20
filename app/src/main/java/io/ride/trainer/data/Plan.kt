package io.ride.trainer.data

import kotlinx.serialization.Serializable
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.util.UUID

/** PLAN-1: one week of a plan. [days] is Monday to Sunday; null is a rest day. */
@Serializable
data class PlanWeek(
    val label: String = "",
    val days: List<Workout?> = List(7) { null },
) {
    /** Always 7 entries, whatever was read from disk. */
    fun day(i: Int): Workout? = days.getOrNull(i)
    val workouts: List<Workout> get() = days.filterNotNull()
    val totalSec: Int get() = workouts.sumOf { it.totalSec }
}

/** PLAN-14: the generator's goals, in plain words. */
@Serializable
enum class Goal(val title: String, val blurb: String) {
    Endurance("Build endurance", "Ride longer comfortably"),
    Fitter("Get fitter", "Get stronger and faster"),
    EaseBackIn("Ease back in", "Return after a break, or keep fitness up when busy"),
    ForADate("Get ready for a date", "Build towards an event or trip"),
}

/** PLAN-3, PLAN-14: what a generated plan was made from. Dates are ISO (yyyy-mm-dd). */
@Serializable
data class PlanAnswers(
    val goal: Goal,
    val start: String,
    val weeks: Int = 8,
    /** Get ready for a date only. */
    val event: String? = null,
    /** Riding weekdays, 1 = Monday … 7 = Sunday. */
    val weekdays: List<Int> = listOf(2, 4, 6),
    /** Hours per week, in half hours (so 6 is 3 hours). */
    val halfHours: Int = 6,
) {
    val startDate: LocalDate get() = LocalDate.parse(start)
    val eventDate: LocalDate? get() = event?.let(LocalDate::parse)
}

/** PLAN-1: a schedule of workouts over several weeks. */
@Serializable
data class Plan(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "New plan",
    val description: String = "",
    val weeks: List<PlanWeek> = listOf(PlanWeek()),
    val answers: PlanAnswers? = null,
) {
    val workoutCount: Int get() = weeks.sumOf { it.workouts.size }
    /** PLAN-11: average hours per week, in seconds. */
    val avgWeekSec: Int get() = if (weeks.isEmpty()) 0 else weeks.sumOf { it.totalSec } / weeks.size
    /** PLAN-11: workouts per week, rounded. */
    val perWeek: Int get() = if (weeks.isEmpty()) 0 else (workoutCount + weeks.size / 2) / weeks.size
}

/** One scheduled day of a started plan (PLAN-5). [rideIds] are the saved rides that count for it. */
@Serializable
data class PlanDay(
    /** The date it's on now; differs from [planned] once moved (PLAN-24). */
    val date: String,
    /** 0-based week of the plan. */
    val week: Int,
    val workout: Workout,
    val rideIds: List<String> = emptyList(),
    /** PLAN-10, PLAN-28: the date it was planned on. Null in records from before PLAN-24, where it's [date]. */
    val planned: String? = null,
) {
    val localDate: LocalDate get() = LocalDate.parse(date)
    val done: Boolean get() = rideIds.isNotEmpty()
    /** PLAN-28: identifies the day within its run, whether or not it has moved. */
    val key: String get() = planned ?: date
    val plannedDate: LocalDate get() = LocalDate.parse(key)
    /** PLAN-26. */
    val moved: Boolean get() = key != date
}

/** PLAN-5. */
enum class DayState { Done, Today, Upcoming, Missed }

fun PlanDay.state(today: LocalDate): DayState = when {
    done -> DayState.Done
    localDate == today -> DayState.Today
    localDate.isAfter(today) -> DayState.Upcoming
    else -> DayState.Missed
}

/**
 * PLAN-4, PLAN-8, PLAN-9, PLAN-10: a plan that was started on a date. It keeps a copy of its scheduled days,
 * so the calendar can show them after the plan is edited or deleted. Active until ended or finished.
 */
@Serializable
data class PlanRun(
    val id: String = UUID.randomUUID().toString(),
    val planId: String,
    val planName: String,
    val start: String,
    /** The day after the plan's last week ends. */
    val until: String,
    val weekLabels: List<String> = emptyList(),
    val days: List<PlanDay> = emptyList(),
    val endedOn: String? = null,
    /** PLAN-14, HIST-18: Get ready for a date's date, flagged on the calendar. */
    val event: String? = null,
) {
    val startDate: LocalDate get() = LocalDate.parse(start)
    val untilDate: LocalDate get() = LocalDate.parse(until)
    val weekCount: Int get() = weekLabels.size

    /** PLAN-9: finished once its last week is over. */
    fun finished(today: LocalDate): Boolean = endedOn == null && !today.isBefore(untilDate)
    fun active(today: LocalDate): Boolean = endedOn == null && today.isBefore(untilDate)

    /** 0-based week containing [date], or null outside the plan. */
    fun weekOf(date: LocalDate): Int? {
        val monday = mondayOf(startDate)
        val w = ((date.toEpochDay() - monday.toEpochDay()) / 7).toInt()
        return w.takeIf { !date.isBefore(monday) && it < weekCount }
    }

    /** PLAN-28: the day with this [PlanDay.key]. */
    fun day(key: String): PlanDay? = days.firstOrNull { it.key == key }

    /** PLAN-25: the days on [date], in the order they were planned. */
    fun daysOn(date: LocalDate): List<PlanDay> = days.filter { it.date == date.toString() }.sortedBy { it.key }

    /** PLAN-25: [date]'s state is its first day not done, or done if all are. Null with nothing scheduled. */
    fun stateOn(date: LocalDate, today: LocalDate): DayState? {
        val on = daysOn(date)
        if (on.isEmpty()) return null
        return on.firstOrNull { !it.done }?.state(today) ?: DayState.Done
    }

    /** PLAN-11, PLAN-25: the first day from [today] on that isn't done. */
    fun next(today: LocalDate): PlanDay? = upcoming(today, 1).firstOrNull()

    /** HOME-3, PLAN-25: the first [count] days from [today] on that aren't done, in date order. */
    fun upcoming(today: LocalDate, count: Int): List<PlanDay> =
        days.filter { !it.done && !it.localDate.isBefore(today) }.sortedWith(compareBy({ it.date }, { it.key })).take(count)

    /** PLAN-24: the dates the day [key] can move to: the rest of its week from [today] on. Empty if it can't move. */
    fun moveTargets(key: String, today: LocalDate): List<LocalDate> {
        val day = day(key)?.takeIf { !it.done && active(today) } ?: return emptyList()
        val monday = mondayOf(startDate).plusWeeks(day.week.toLong())
        return (0L until 7L).map { monday.plusDays(it) }.filter { !it.isBefore(today) && it != day.localDate }
    }

    /** PLAN-24: the day [key] moved to [to]. Null if it can't go there. */
    fun move(key: String, to: LocalDate, today: LocalDate): PlanRun? {
        if (to !in moveTargets(key, today)) return null
        return copy(days = days.map { if (it.key == key) it.copy(date = to.toString(), planned = it.key) else it }
            .sortedWith(compareBy({ it.date }, { it.key })))
    }
}

fun mondayOf(date: LocalDate): LocalDate = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

/**
 * PLAN-4: lays [plan] onto the calendar. Week 1 is the week containing [start]; its days before [start]
 * are skipped.
 */
fun schedule(plan: Plan, start: LocalDate): List<PlanDay> {
    val monday = mondayOf(start)
    return plan.weeks.flatMapIndexed { w, week ->
        (0 until 7).mapNotNull { d ->
            val workout = week.day(d) ?: return@mapNotNull null
            val date = monday.plusDays(7L * w + d)
            if (date.isBefore(start)) null else PlanDay(date.toString(), w, workout, planned = date.toString())
        }
    }
}

/** PLAN-4: a new run of [plan] from [start]. */
fun startRun(plan: Plan, start: LocalDate, event: LocalDate? = plan.answers?.eventDate): PlanRun = PlanRun(
    planId = plan.id,
    planName = plan.name,
    start = start.toString(),
    until = mondayOf(start).plusWeeks(plan.weeks.size.toLong()).toString(),
    weekLabels = plan.weeks.map { it.label },
    days = schedule(plan, start),
    event = event?.toString(),
)

/**
 * PLAN-7: [run] with [plan]'s changes applied to every day not yet done. Done days keep their rides and date.
 * PLAN-27: days not done go back to the dates [plan] schedules, undoing any moves.
 */
fun PlanRun.replan(plan: Plan): PlanRun {
    val done = days.filter { it.done }
    val doneKeys = done.map { it.key }.toSet()
    val fresh = schedule(plan, startDate).filterNot { it.key in doneKeys }
    return copy(
        planName = plan.name,
        until = mondayOf(startDate).plusWeeks(plan.weeks.size.toLong()).toString(),
        weekLabels = plan.weeks.map { it.label },
        days = (done + fresh).sortedWith(compareBy({ it.date }, { it.key })),
    )
}

/** PLAN-27: some day not done has moved, so editing the plan would put it back. */
val PlanRun.hasMovedDays: Boolean get() = days.any { it.moved && !it.done }

/** PLAN-8: ended on [today]. Upcoming days go; past days, done or missed, stay as a record. */
fun PlanRun.end(today: LocalDate): PlanRun =
    copy(endedOn = today.toString(), days = days.filter { it.done || it.localDate.isBefore(today) })

/**
 * PLAN-5: counts a saved ride for its scheduled day [key] (PLAN-28) if at least half the workout was ridden.
 * Returns null if nothing changed.
 */
fun PlanRun.withRide(key: String, rideId: String, riddenSec: Int): PlanRun? {
    val day = day(key) ?: return null
    if (riddenSec * 2 < day.workout.totalSec || rideId in day.rideIds) return null
    return copy(days = days.map { if (it.key == day.key) it.copy(rideIds = it.rideIds + rideId) else it })
}

/** PLAN-5: a deleted ride no longer counts. Returns null if nothing changed. */
fun PlanRun.withoutRide(rideId: String): PlanRun? {
    if (days.none { rideId in it.rideIds }) return null
    return copy(days = days.map { it.copy(rideIds = it.rideIds - rideId) })
}

/**
 * PLAN-12: one row of a plan's week on its detail screen. [weekday] is 1 (Monday) to 7. For the active plan,
 * [date] is the day's date and [day] its record; [day] is null for a day skipped before the start (PLAN-4).
 */
data class WeekRow(val weekday: Int, val workout: Workout, val date: LocalDate? = null, val day: PlanDay? = null)

/**
 * PLAN-12: the rows of [week] (0-based [w]). For the active [run], they're its days, at their dates now
 * (PLAN-25, PLAN-26), with days skipped before the start shown at their dates.
 */
fun weekRows(week: PlanWeek, w: Int, run: PlanRun?): List<WeekRow> {
    if (run == null) return (0 until 7).mapNotNull { d -> week.day(d)?.let { WeekRow(d + 1, it) } }
    val monday = mondayOf(run.startDate).plusWeeks(w.toLong())
    val inRun = run.days.filter { it.week == w }
    val keys = inRun.map { it.key }.toSet()
    val skipped = (0 until 7).mapNotNull { d ->
        val date = monday.plusDays(d.toLong())
        week.day(d)?.takeIf { date.toString() !in keys }?.let { WeekRow(d + 1, it, date) }
    }
    return (inRun.map { WeekRow(it.localDate.dayOfWeek.value, it.workout, it.localDate, it) } + skipped)
        .sortedWith(compareBy({ it.date }, { it.day?.key }))
}

/** PLAN-11: "Week 3 of 8 · Building". */
fun PlanRun.weekText(week: Int): String =
    listOf("Week ${week + 1} of $weekCount", weekLabels.getOrNull(week).orEmpty()).filter { it.isNotBlank() }.joinToString(" · ")
