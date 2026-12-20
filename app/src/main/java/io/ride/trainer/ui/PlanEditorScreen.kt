package io.ride.trainer.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.ride.trainer.AppViewModel
import io.ride.trainer.data.Plan
import io.ride.trainer.data.PlanGenerator
import io.ride.trainer.data.PlanWeek
import io.ride.trainer.data.Workout
import io.ride.trainer.data.hasMovedDays
import io.ride.trainer.data.withNewIds

/** PLAN-13: the week [w], day [d] of [plan] set to [workout] (null for rest). */
fun Plan.withDay(w: Int, d: Int, workout: Workout?): Plan = copy(
    weeks = weeks.mapIndexed { i, week ->
        if (i != w) week else week.copy(days = (0 until 7).map { k -> if (k == d) workout else week.day(k) })
    },
)

/**
 * PLAN-13: edits the plan in [AppViewModel.planDraft], which the caller sets (and [AppViewModel.planDraftOriginal],
 * to tell whether it changed). [onEditDay] opens the workout editor on one day's copy, or on a new workout.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanEditorScreen(vm: AppViewModel, onEditDay: (week: Int, day: Int, new: Boolean) -> Unit, onDone: () -> Unit) {
    val draft by vm.planDraft.collectAsStateWithLifecycle()
    val plan = draft ?: return
    val original = vm.planDraftOriginal
    val isNew = original == null || vm.plans.get(plan.id) == null
    val dirty = plan != original
    var confirmDiscard by remember { mutableStateOf(false) }
    var dayMenu by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var choosing by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    // PLAN-27: saving the active plan puts its moved days back.
    val movesReset = remember(plan.id) { vm.plans.active(vm.today())?.takeIf { it.planId == plan.id }?.hasMovedDays == true }

    fun update(p: Plan) { vm.planDraft.value = p }
    val valid = plan.name.isNotBlank() && plan.workoutCount > 0
    fun save() {
        vm.plans.save(plan.copy(name = plan.name.trim()), vm.today())
        onDone()
    }
    fun leave() = onDone()

    BackHandler { if (dirty) confirmDiscard = true else leave() }

    Scaffold(
        topBar = {
            ForestHeader(skyline = 8.dp) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                    windowInsets = WindowInsets(0, 0, 0, 0),
                    title = { Text(if (isNew) "New plan" else "Edit plan") },
                    navigationIcon = { TextButton(onClick = { if (dirty) confirmDiscard = true else leave() }) { Text("Cancel") } },
                    actions = { Button(onClick = ::save, enabled = valid) { Text("Save") } },
                )
            }
        },
    ) { pad ->
        LazyColumn(
            modifier = Modifier.padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (movesReset) item {
                Text("Saving puts moved days back on their planned days.", color = muted)
            }
            item {
                OutlinedTextField(
                    value = plan.name, onValueChange = { update(plan.copy(name = it)) },
                    label = { Text("Plan name") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                OutlinedTextField(
                    value = plan.description, onValueChange = { update(plan.copy(description = it)) },
                    label = { Text("Description (optional)") }, modifier = Modifier.fillMaxWidth(),
                )
            }
            plan.weeks.forEachIndexed { w, week ->
                item(key = "week$w") {
                    WeekCard(
                        index = w,
                        week = week,
                        count = plan.weeks.size,
                        onLabel = { l -> update(plan.copy(weeks = plan.weeks.mapIndexed { i, x -> if (i == w) x.copy(label = l) else x })) },
                        onDay = { d -> dayMenu = w to d },
                        onMove = { delta ->
                            val list = plan.weeks.toMutableList()
                            list.add(w + delta, list.removeAt(w))
                            update(plan.copy(weeks = list))
                        },
                        onDuplicate = {
                            val list = plan.weeks.toMutableList()
                            list.add(w + 1, week.copyWithNewIds())
                            update(plan.copy(weeks = list))
                        },
                        onDelete = { update(plan.copy(weeks = plan.weeks.filterIndexed { i, _ -> i != w })) },
                    )
                }
            }
            item {
                OutlinedButton(
                    onClick = { update(plan.copy(weeks = plan.weeks + (plan.weeks.lastOrNull()?.copyWithNewIds() ?: PlanWeek()))) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Add week") }
            }
            if (!valid) {
                item { Text("A plan needs a name and at least one workout.", color = muted) }
            }
        }
    }

    dayMenu?.let { (w, d) ->
        val current = plan.weeks.getOrNull(w)?.day(d)
        AlertDialog(
            onDismissRequest = { dayMenu = null },
            title = { Text("Week ${w + 1}, ${weekdayName(d + 1)}") },
            text = {
                Column {
                    MenuLine("Choose a workout") { dayMenu = null; choosing = w to d }
                    MenuLine("New workout") { dayMenu = null; onEditDay(w, d, true) }
                    if (current != null) {
                        MenuLine("Edit this workout") { dayMenu = null; onEditDay(w, d, false) }
                        MenuLine("Rest day") { dayMenu = null; update(plan.withDay(w, d, null)) }
                    }
                }
            },
            confirmButton = { DialogButton("Cancel") { dayMenu = null } },
        )
    }

    choosing?.let { (w, d) ->
        val library by vm.workouts.workouts.collectAsStateWithLifecycle()
        AlertDialog(
            onDismissRequest = { choosing = null },
            title = { Text("Choose a workout") },
            text = {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(library, key = { it.id }) { wk ->
                        Column(Modifier.fillMaxWidth().clickable {
                            // PLAN-2: the plan keeps its own copy.
                            update(plan.withDay(w, d, wk.withNewIds()))
                            choosing = null
                        }.padding(vertical = 8.dp)) {
                            Text(wk.name, style = MaterialTheme.typography.titleSmall)
                            Text(workoutLength(wk), style = MaterialTheme.typography.bodySmall, color = muted)
                            ZoneBar(wk.segments, Modifier.padding(top = 4.dp))
                        }
                    }
                }
            },
            confirmButton = { DialogButton("Cancel") { choosing = null } },
        )
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text("Discard changes?") },
            confirmButton = { DialogButton("Discard") { confirmDiscard = false; leave() } },
            dismissButton = {
                if (valid) DialogButton("Save") { confirmDiscard = false; save() }
                else DialogButton("Keep editing") { confirmDiscard = false }
            },
        )
    }
}

private fun PlanWeek.copyWithNewIds() = copy(days = days.map { it?.withNewIds() })

@Composable
private fun MenuLine(text: String, onClick: () -> Unit) {
    Text(text, Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp), style = MaterialTheme.typography.bodyLarge)
}

@Composable
private fun WeekCard(
    index: Int,
    week: PlanWeek,
    count: Int,
    onLabel: (String) -> Unit,
    onDay: (Int) -> Unit,
    onMove: (Int) -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    RideCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Week ${index + 1}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.width(80.dp))
                OutlinedTextField(
                    value = week.label, onValueChange = onLabel, label = { Text("Label") },
                    singleLine = true, modifier = Modifier.weight(1f),
                )
            }
            Text(
                "${PlanGenerator.hoursText((week.totalSec + 30) / 60)} of riding",
                style = MaterialTheme.typography.bodySmall, color = muted,
            )
            (0 until 7).forEach { d ->
                val w = week.day(d)
                Row(
                    Modifier.fillMaxWidth().clickable { onDay(d) }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(weekdayName(d + 1), style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(48.dp))
                    if (w == null) {
                        Text("Rest", color = muted, modifier = Modifier.weight(1f))
                    } else {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${w.name} · ${workoutLength(w)}",
                                style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            ZoneBar(w.segments, Modifier.padding(top = 2.dp))
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = { onMove(-1) }, enabled = index > 0) { Text("↑") }
                TextButton(onClick = { onMove(1) }, enabled = index < count - 1) { Text("↓") }
                TextButton(onClick = onDuplicate) { Text("Duplicate") }
                Box { TextButton(onClick = onDelete, enabled = count > 1) { Text("Delete") } }
            }
        }
    }
}
