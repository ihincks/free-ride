package io.ride.trainer.ui

import android.Manifest
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.ride.trainer.AppViewModel
import io.ride.trainer.Reminders
import io.ride.trainer.data.Goal
import io.ride.trainer.data.Plan
import io.ride.trainer.data.PlanDay
import io.ride.trainer.data.PlanGenerator
import io.ride.trainer.data.PlanRun
import io.ride.trainer.data.mondayOf
import io.ride.trainer.data.state
import io.ride.trainer.data.weekRows
import io.ride.trainer.data.weekText
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** PLAN-11: "8 weeks · 3 a week · 3 h a week". */
private fun planSummary(p: Plan): String = listOf(
    "${p.weeks.size} week${if (p.weeks.size == 1) "" else "s"}",
    "${p.perWeek} a week",
    "${PlanGenerator.hoursText((p.avgWeekSec + 30) / 60)} a week",
).joinToString(" · ")

/** PLAN-11: the Plan tab. */
@Composable
fun PlansScreen(
    vm: AppViewModel,
    onOpenPlan: (String) -> Unit,
    onRideDay: (runId: String, date: String) -> Unit,
    onGenerate: () -> Unit,
    onNewBlank: () -> Unit,
    /** PLAN-23: shows [AppViewModel.preview]. */
    onPreview: () -> Unit,
) {
    val plans by vm.plans.plans.collectAsStateWithLifecycle()
    val runs by vm.plans.runs.collectAsStateWithLifecycle()
    val today = vm.today()
    val active = remember(runs, today) { vm.plans.active(today) }
    val finished = remember(runs, today) { vm.plans.justFinished(today) }
    var confirmEnd by remember { mutableStateOf(false) }
    var confirmRestore by remember { mutableStateOf(false) }
    var newMenu by remember { mutableStateOf(false) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    Scaffold { pad ->
        LazyColumn(
            modifier = Modifier.padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (active != null) {
                item {
                    ActivePlanCard(
                        active, today, onRideDay,
                        onPreview = { day -> vm.preview.value = AppViewModel.Preview(day.workout, active.id, day.key); onPreview() },
                        onView = { onOpenPlan(active.planId) }, onEnd = { confirmEnd = true },
                    )
                }
            } else if (finished != null) {
                item {
                    val done = finished.days.count { it.done }
                    RideCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Finished: ${finished.planName}", style = MaterialTheme.typography.titleMedium)
                            Text("You did $done of ${finished.days.size} workouts. Choose or make your next plan below.", color = muted)
                        }
                    }
                }
            }
            item { ReminderRow(vm) } // PLAN-30
            item {
                Text("Saved plans", style = MaterialTheme.typography.titleMedium)
            }
            if (plans.isEmpty()) {
                item {
                    Text(
                        "A training plan schedules workouts over several weeks, building up gradually with easier weeks to recover.",
                        color = muted,
                    )
                }
            }
            items(plans, key = { it.id }) { p ->
                RideCard(Modifier.fillMaxWidth().clickable { onOpenPlan(p.id) }) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(p.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            planSummary(p) + if (active?.planId == p.id) " · active" else "",
                            style = MaterialTheme.typography.bodyMedium, color = muted,
                        )
                    }
                }
            }
            // PLAN-11, PLAN-22: secondary buttons under the list, one above the other.
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box {
                        OutlinedButton(onClick = { newMenu = true }) { Text("New plan format") }
                        DropdownMenu(expanded = newMenu, onDismissRequest = { newMenu = false }) {
                            DropdownMenuItem(text = { Text("Make a plan for me") }, onClick = { newMenu = false; onGenerate() })
                            DropdownMenuItem(text = { Text("Start from scratch") }, onClick = { newMenu = false; onNewBlank() })
                        }
                    }
                    OutlinedButton(onClick = { confirmRestore = true }) { Text("Restore starter plans") }
                }
            }
        }
    }

    if (confirmEnd && active != null) {
        AlertDialog(
            onDismissRequest = { confirmEnd = false },
            title = { Text("End ${active.planName}?") },
            text = { Text("Its upcoming workouts are taken off the calendar. Past days stay as a record.") },
            confirmButton = { DialogButton("End plan") { confirmEnd = false; vm.plans.end(vm.today()) } },
            dismissButton = { DialogButton("Keep going") { confirmEnd = false } },
        )
    }

    // PLAN-29
    if (confirmRestore) {
        AlertDialog(
            onDismissRequest = { confirmRestore = false },
            title = { Text("Restore starter plans?") },
            text = { Text("This adds back any starter plan that's missing. Your other plans and the active plan aren't changed.") },
            confirmButton = { DialogButton("Restore") { confirmRestore = false; vm.plans.restoreStarters() } },
            dismissButton = { DialogButton("Cancel") { confirmRestore = false } },
        )
    }
}

/** PLAN-30: the morning reminder's switch and time. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderRow(vm: AppViewModel) {
    val context = LocalContext.current
    val on by vm.settings.reminderOn.collectAsStateWithLifecycle()
    val minutes by vm.settings.reminderMinutes.collectAsStateWithLifecycle()
    var allowed by remember { mutableStateOf(Reminders.allowed(context)) }
    var denied by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    // Notifications can be turned on or off in Android settings while Ride is in the background.
    LifecycleResumeEffect(Unit) {
        allowed = Reminders.allowed(context)
        onPauseOrDispose {}
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        allowed = Reminders.allowed(context)
        if (granted && allowed) vm.setReminderOn(true) else denied = true
    }
    val is24 = DateFormat.is24HourFormat(context)
    val time = LocalTime.of(minutes / 60, minutes % 60).format(DateTimeFormatter.ofPattern(if (is24) "H:mm" else "h:mm a"))
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    RideCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Morning reminder", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = { picking = true }) { Text(time) }
                Switch(
                    checked = on,
                    onCheckedChange = { turnOn ->
                        when {
                            !turnOn -> vm.setReminderOn(false)
                            Reminders.allowed(context) -> { allowed = true; vm.setReminderOn(true) }
                            else -> ask.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                )
            }
            if (!allowed && (on || denied)) {
                Text("Notifications are off for Ride in Android settings.", style = MaterialTheme.typography.bodyMedium, color = muted)
            }
        }
    }

    if (picking) {
        val state = rememberTimePickerState(initialHour = minutes / 60, initialMinute = minutes % 60, is24Hour = is24)
        AlertDialog(
            onDismissRequest = { picking = false },
            title = { Text("Reminder time") },
            text = { TimePicker(state) },
            confirmButton = { DialogButton("Set") { picking = false; vm.setReminderMinutes(state.hour * 60 + state.minute) } },
            dismissButton = { DialogButton("Cancel") { picking = false } },
        )
    }
}

/** PLAN-11: the active plan: its week, its days' marks, and the next workout to ride. */
@Composable
private fun ActivePlanCard(
    run: PlanRun,
    today: LocalDate,
    onRideDay: (String, String) -> Unit,
    onPreview: (PlanDay) -> Unit,
    onView: () -> Unit,
    onEnd: () -> Unit,
) {
    val week = run.weekOf(today) ?: 0
    val monday = mondayOf(today)
    val next = run.next(today)
    RideCard(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(run.planName, style = MaterialTheme.typography.titleLarge)
            Text(run.weekText(week), style = MaterialTheme.typography.bodyMedium)
            Row(Modifier.fillMaxWidth()) {
                (0 until 7).forEach { d ->
                    val date = monday.plusDays(d.toLong())
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(weekdayName(d + 1).take(2), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
                        DayMark(run.stateOn(date, today))
                    }
                }
            }
            if (next != null) {
                HorizontalDivider(color = Palette.line)
                PlanDayRow(
                    whenText = if (next.localDate == today) "Today" else shortDate(next.localDate),
                    workout = next.workout,
                    state = null,
                    onRide = { onRideDay(run.id, next.key) },
                    onClick = { onPreview(next) },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onView) { Text("View plan") }
                TextButton(onClick = onEnd) { Text("End plan") }
            }
        }
    }
}

/**
 * PLAN-12: a plan's weeks and days. For the active plan, each day's date and state, and a Ride button for days
 * not yet done. [draft] is a generated plan not yet saved (PLAN-14), shown with Save buttons.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanDetailScreen(
    vm: AppViewModel,
    planId: String?,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onMakeAgain: (String) -> Unit,
    onRideDay: (runId: String, date: String) -> Unit,
    /** PLAN-23: shows [AppViewModel.preview]. */
    onPreview: () -> Unit,
    /** Draft only: back to the generator's answers. */
    onChangeAnswers: () -> Unit = {},
    /** Draft only: saved; leave the generator. */
    onSaved: (String) -> Unit = {},
) {
    val plans by vm.plans.plans.collectAsStateWithLifecycle()
    val runs by vm.plans.runs.collectAsStateWithLifecycle()
    val draft by vm.planDraft.collectAsStateWithLifecycle()
    val isDraft = planId == null
    val plan = if (isDraft) draft else plans.firstOrNull { it.id == planId }
    val today = vm.today()
    val active = remember(runs, today) { vm.plans.active(today) }
    val run = active?.takeIf { it.planId == plan?.id }
    var askStart by remember { mutableStateOf(false) }
    // PLAN-4: starting while another plan is active confirms ending it first.
    var confirmReplace by remember { mutableStateOf(false) }
    val beginStart: () -> Unit = { if (active != null && run == null) confirmReplace = true else askStart = true }
    var confirmDelete by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    Scaffold(
        topBar = {
            ForestHeader(skyline = 8.dp) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                    windowInsets = WindowInsets(0, 0, 0, 0),
                    title = { Text(plan?.name ?: "Plan") },
                    navigationIcon = { TextButton(onClick = onBack) { Text("Back") } },
                    actions = {
                        if (plan != null && !isDraft) Box {
                            TextButton(onClick = { menu = true }) { Text("⋮") }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(text = { Text("Edit") }, onClick = { menu = false; onEdit(plan.id) })
                                DropdownMenuItem(text = { Text("Duplicate") }, onClick = {
                                    menu = false
                                    vm.plans.duplicate(plan.id)?.let { onBack() }
                                })
                                if (plan.answers != null) {
                                    DropdownMenuItem(text = { Text("Make again") }, onClick = { menu = false; onMakeAgain(plan.id) })
                                }
                                DropdownMenuItem(text = { Text("Delete") }, onClick = { menu = false; confirmDelete = true })
                            }
                        }
                    },
                )
            }
        },
    ) { pad ->
        if (plan == null) {
            Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.Center) { Text("This plan no longer exists.") }
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (plan.description.isNotBlank()) Text(plan.description, color = muted)
                    plan.answers?.let { a ->
                        Text(
                            listOfNotNull(
                                a.goal.title,
                                a.weekdays.sorted().joinToString(", ") { weekdayName(it) },
                                "up to ${PlanGenerator.hoursText(a.halfHours * 30)} a week",
                                if (a.goal == Goal.ForADate) a.eventDate?.let { "for ${shortDate(it)}" } else null,
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodyMedium, color = muted,
                        )
                    }
                    Text(planSummary(plan), style = MaterialTheme.typography.bodyMedium)
                    if (isDraft) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = beginStart) { Text("Save and start") }
                            OutlinedButton(onClick = { vm.plans.save(plan, today); onSaved(plan.id) }) { Text("Save") }
                        }
                        TextButton(onClick = onChangeAnswers) { Text("Change answers") }
                    } else if (run != null) {
                        Text("Active · started ${shortDate(run.startDate)}", color = Palette.accentBright)
                    } else {
                        Button(onClick = beginStart) { Text("Start this plan") }
                    }
                }
            }
            plan.weeks.forEachIndexed { w, week ->
                item(key = "week$w") {
                    RideCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text(
                                listOf("Week ${w + 1}", week.label).filter { it.isNotBlank() }.joinToString(" · "),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                if (week.workouts.isEmpty()) "Rest week" else "${PlanGenerator.hoursText((week.totalSec + 30) / 60)} of riding",
                                style = MaterialTheme.typography.bodySmall, color = muted,
                            )
                            val r = run
                            weekRows(week, w, r).forEach { row ->
                                val day = row.day
                                PlanDayRow(
                                    whenText = row.date?.let { shortDate(it) } ?: weekdayName(row.weekday),
                                    workout = row.workout,
                                    state = day?.state(today),
                                    onRide = if (r != null && day != null && !day.done) ({ onRideDay(r.id, day.key) }) else null,
                                    onClick = {
                                        vm.preview.value = AppViewModel.Preview(row.workout, day?.let { r?.id }, day?.key)
                                        onPreview()
                                    },
                                    subtitle = day?.let(::movedFrom),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmReplace && plan != null && active != null) {
        AlertDialog(
            onDismissRequest = { confirmReplace = false },
            title = { Text("End ${active.planName}?") },
            text = {
                Text(
                    "Only one plan can be active. Starting ${plan.name} ends ${active.planName}: its upcoming " +
                        "workouts are taken off the calendar, and past days stay as a record.",
                )
            },
            confirmButton = { DialogButton("End it and continue") { confirmReplace = false; askStart = true } },
            dismissButton = { DialogButton("Cancel") { confirmReplace = false } },
        )
    }

    if (askStart && plan != null) {
        StartPlanDialog(
            vm = vm,
            plan = plan,
            initial = if (isDraft) plan.answers?.startDate ?: today else today,
            onDismiss = { askStart = false },
            onStart = { start ->
                askStart = false
                if (isDraft) vm.plans.save(plan, today)
                vm.plans.start(plan.id, start, vm.today())
                if (isDraft) onSaved(plan.id)
            },
        )
    }

    if (confirmDelete && plan != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete \"${plan.name}\"?") },
            text = {
                Text(
                    if (run != null) "This plan is active; deleting it ends it. Past days stay on the calendar."
                    else "This can't be undone.",
                )
            },
            confirmButton = { DialogButton("Delete") { confirmDelete = false; vm.plans.delete(plan.id, vm.today()); onBack() } },
            dismissButton = { DialogButton("Cancel") { confirmDelete = false } },
        )
    }
}

/** PLAN-4: pick a start date. Ending another active plan is confirmed before this. */
@Composable
private fun StartPlanDialog(vm: AppViewModel, plan: Plan, initial: LocalDate, onDismiss: () -> Unit, onStart: (LocalDate) -> Unit) {
    val today = vm.today()
    var start by remember { mutableStateOf(if (initial.isBefore(today)) today else initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Start ${plan.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Start date")
                DateButton(start, { start = it }, allowed = { !it.isBefore(today) })
                Text("Week 1 is the week containing this date.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { DialogButton("Start") { onStart(start) } },
        dismissButton = { DialogButton("Cancel", onDismiss) },
    )
}
