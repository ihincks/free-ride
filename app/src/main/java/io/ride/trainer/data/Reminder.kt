package io.ride.trainer.data

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * PLAN-31: what the morning reminder says. [single] is the day's key (PLAN-28) when there's one workout,
 * so tapping can open its preview (PLAN-32); null with several.
 */
data class ReminderText(val title: String, val text: String, val runId: String, val single: String?)

/** PLAN-31, PLAN-33: the reminder for [today] from [run], the active plan as it is now; null if there's none. */
fun reminderFor(run: PlanRun?, today: LocalDate): ReminderText? {
    if (run == null || !run.active(today)) return null
    val due = run.daysOn(today).filter { !it.done }
    val first = due.firstOrNull() ?: return null
    return if (due.size == 1) {
        val week = run.weekText(first.week)
        ReminderText(
            title = "Today: ${first.workout.name}",
            text = listOf(lengthText(first.workout), week).filter { it.isNotBlank() }.joinToString(" · "),
            runId = run.id,
            single = first.key,
        )
    } else {
        ReminderText(
            title = "Today: ${due.size} workouts",
            text = due.joinToString(", ") { "${it.workout.name} ${lengthText(it.workout)}" },
            runId = run.id,
            single = null,
        )
    }
}

/** PLAN-12's workout length, e.g. "45 min". */
private fun lengthText(w: Workout): String = PlanGenerator.hoursText((w.totalSec + 30) / 60)

/** PLAN-30: the default reminder time, in minutes after midnight. */
const val DEFAULT_REMINDER_MINUTES = 7 * 60

/**
 * PLAN-33: the next reminder after [now], at [minutes] after midnight: later today if that's still to come,
 * otherwise tomorrow. A reminder whose time has passed (the phone was off) isn't made up.
 */
fun nextReminderAt(now: LocalDateTime, minutes: Int): LocalDateTime {
    val time = LocalTime.of((minutes / 60).coerceIn(0, 23), (minutes % 60).coerceIn(0, 59))
    val today = now.toLocalDate().atTime(time)
    return if (today.isAfter(now)) today else today.plusDays(1)
}
