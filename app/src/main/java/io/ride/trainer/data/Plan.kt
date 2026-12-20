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
    val date: String,
    /** 0-based week of the plan. */
    val week: Int,
    val workout: Workout,
    val rideIds: List<String> = emptyList(),
) {
    val localDate: LocalDate get() = LocalDate.parse(date)
    val done: Boolean get() = rideIds.isNotEmpty()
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

    fun day(date: LocalDate): PlanDay? = days.firstOrNull { it.date == date.toString() }

    /** HOME-1, PLAN-11: the first day from [today] on that isn't done. */
    fun next(today: LocalDate): PlanDay? =
        days.filter { !it.done && !it.localDate.isBefore(today) }.minByOrNull { it.date }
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
            if (date.isBefore(start)) null else PlanDay(date.toString(), w, workout)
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

/** PLAN-7: [run] with [plan]'s changes applied to every day not yet done. Done days keep their rides. */
fun PlanRun.replan(plan: Plan): PlanRun {
    val done = days.filter { it.done }
    val doneDates = done.map { it.date }.toSet()
    val fresh = schedule(plan, startDate).filterNot { it.date in doneDates }
    return copy(
        planName = plan.name,
        until = mondayOf(startDate).plusWeeks(plan.weeks.size.toLong()).toString(),
        weekLabels = plan.weeks.map { it.label },
        days = (done + fresh).sortedBy { it.date },
    )
}

/** PLAN-8: ended on [today]. Upcoming days go; past days, done or missed, stay as a record. */
fun PlanRun.end(today: LocalDate): PlanRun =
    copy(endedOn = today.toString(), days = days.filter { it.done || it.localDate.isBefore(today) })

/**
 * PLAN-5: counts a saved ride for its scheduled day if at least half the workout was ridden.
 * Returns null if nothing changed.
 */
fun PlanRun.withRide(date: LocalDate, rideId: String, riddenSec: Int): PlanRun? {
    val day = day(date) ?: return null
    if (riddenSec * 2 < day.workout.totalSec || rideId in day.rideIds) return null
    return copy(days = days.map { if (it.date == day.date) it.copy(rideIds = it.rideIds + rideId) else it })
}

/** PLAN-5: a deleted ride no longer counts. Returns null if nothing changed. */
fun PlanRun.withoutRide(rideId: String): PlanRun? {
    if (days.none { rideId in it.rideIds }) return null
    return copy(days = days.map { it.copy(rideIds = it.rideIds - rideId) })
}

/** PLAN-11: "Week 3 of 8 · Building". */
fun PlanRun.weekText(week: Int): String =
    listOf("Week ${week + 1} of $weekCount", weekLabels.getOrNull(week).orEmpty()).filter { it.isNotBlank() }.joinToString(" · ")
