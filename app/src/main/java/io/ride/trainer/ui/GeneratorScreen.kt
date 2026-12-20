package io.ride.trainer.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.ride.trainer.AppViewModel
import io.ride.trainer.data.Goal
import io.ride.trainer.data.PlanAnswers
import io.ride.trainer.data.PlanGenerator
import io.ride.trainer.data.Zones
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** PLAN-14: next Monday, or today if today is Monday. */
fun defaultPlanStart(today: LocalDate): LocalDate = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY))

/**
 * PLAN-14: Make a plan for me. [from] fills the answers in from an earlier plan (Make again, PLAN-12).
 * [onMade] shows the plan, which is in [AppViewModel.planDraft], before it's saved.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GeneratorScreen(vm: AppViewModel, from: PlanAnswers?, onMade: () -> Unit, onBack: () -> Unit) {
    val today = vm.today()
    val firstStart = defaultPlanStart(today)
    // Plain values so the answers survive a trip to the preview and back.
    var goal by rememberSaveable { mutableIntStateOf(from?.goal?.ordinal ?: Goal.Fitter.ordinal) }
    var start by rememberSaveable {
        mutableLongStateOf((from?.startDate?.takeIf { !it.isBefore(today) } ?: firstStart).toEpochDay())
    }
    var weeks by rememberSaveable { mutableIntStateOf(from?.weeks ?: 8) }
    var event by rememberSaveable {
        mutableLongStateOf(
            (from?.eventDate?.takeIf { it.isAfter(today) }
                ?: firstStart.plusWeeks(8).with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY))).toEpochDay()
        )
    }
    var days by rememberSaveable { mutableStateOf((from?.weekdays ?: listOf(2, 4, 6)).joinToString(",")) }
    var halfHours by rememberSaveable { mutableIntStateOf(from?.halfHours ?: 6) }
    val maxHr by vm.settings.maxHr.collectAsStateWithLifecycle()
    var maxHrText by rememberSaveable { mutableStateOf("") }
    val suggestion by produceState<Int?>(null) { value = vm.suggestedMaxHr() }

    val g = Goal.entries[goal]
    val startDate = LocalDate.ofEpochDay(start)
    val eventDate = LocalDate.ofEpochDay(event)
    val weekdays = days.split(",").mapNotNull { it.toIntOrNull() }.sorted()
    val answers = PlanAnswers(
        goal = g,
        start = startDate.toString(),
        weeks = weeks,
        event = if (g == Goal.ForADate) eventDate.toString() else null,
        weekdays = weekdays,
        halfHours = halfHours,
    )
    val valid = PlanGenerator.valid(answers)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    Scaffold(
        topBar = {
            ForestHeader(skyline = 8.dp) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                    windowInsets = WindowInsets(0, 0, 0, 0),
                    title = { Text("Make a plan") },
                    navigationIcon = { TextButton(onClick = onBack) { Text("Cancel") } },
                )
            }
        },
    ) { pad ->
        LazyColumn(
            modifier = Modifier.padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Heading("What's it for?")
                    Goal.entries.forEach { option ->
                        val selected = option == g
                        RideCard(
                            Modifier.fillMaxWidth().clickable { goal = option.ordinal },
                            colors = if (selected) CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                            else CardDefaults.cardColors(),
                        ) {
                            Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                                Text(option.title, style = MaterialTheme.typography.titleMedium)
                                Text(option.blurb, style = MaterialTheme.typography.bodyMedium, color = if (selected) Palette.onAccent else muted)
                            }
                        }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Heading("Start")
                    DateButton(startDate, { start = it.toEpochDay() }, allowed = { !it.isBefore(today) })
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (g == Goal.ForADate) {
                        Heading("The date")
                        val lo = startDate.plusWeeks(PlanGenerator.eventWeeksRange.first.toLong())
                        val hi = startDate.plusWeeks(PlanGenerator.eventWeeksRange.last.toLong())
                        DateButton(eventDate, { event = it.toEpochDay() }, allowed = { !it.isBefore(lo) && !it.isAfter(hi) })
                        if (eventDate.isBefore(lo) || eventDate.isAfter(hi)) {
                            Text("Pick a date 4 to 20 weeks after the start.", color = TargetColors.near)
                        }
                    } else {
                        Heading("How long")
                        Stepper(
                            "$weeks weeks",
                            onMinus = { weeks = (weeks - 1).coerceIn(PlanGenerator.weekRange) },
                            onPlus = { weeks = (weeks + 1).coerceIn(PlanGenerator.weekRange) },
                        )
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Heading("Riding days")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (1..7).forEach { d ->
                            val on = d in weekdays
                            FilterChip(
                                selected = on,
                                onClick = {
                                    val next = if (on) weekdays - d else weekdays + d
                                    if (next.size <= PlanGenerator.dayCountRange.last) days = next.sorted().joinToString(",")
                                },
                                label = { Text(weekdayName(d)) },
                            )
                        }
                    }
                    Text("Pick 2 to 6 days.", style = MaterialTheme.typography.bodySmall, color = if (weekdays.size < 2) TargetColors.near else muted)
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Heading("Hours per week")
                    Stepper(
                        PlanGenerator.hoursText(halfHours * 30),
                        onMinus = { halfHours = (halfHours - 1).coerceIn(PlanGenerator.halfHourRange) },
                        onPlus = { halfHours = (halfHours + 1).coerceIn(PlanGenerator.halfHourRange) },
                    )
                    Text("The most the plan will ask for in a week. Most weeks are a little less.", style = MaterialTheme.typography.bodySmall, color = muted)
                }
            }
            if (maxHr == null) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Heading("Your max heart rate")
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = maxHrText,
                                onValueChange = { v -> if (v.length <= 3 && v.all(Char::isDigit)) maxHrText = v },
                                label = { Text("bpm") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.width(120.dp),
                            )
                            suggestion?.takeIf { Zones.isValidMaxHr(it) }?.let { s ->
                                TextButton(onClick = { maxHrText = s.toString() }) { Text("Use $s, the highest in your rides") }
                            }
                        }
                        Text(
                            "Optional. Without it, workouts still say how each part should feel.",
                            style = MaterialTheme.typography.bodySmall, color = muted,
                        )
                    }
                }
            }
            item {
                Button(
                    onClick = {
                        maxHrText.toIntOrNull()?.let { vm.settings.setMaxHr(it) }
                        vm.planDraft.value = PlanGenerator.generate(answers)
                        onMade()
                    },
                    enabled = valid,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Make plan") }
            }
        }
    }
}

@Composable
private fun Heading(text: String) = Text(text, style = MaterialTheme.typography.titleMedium)

@Composable
private fun Stepper(value: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = onMinus) { Text("–", style = MaterialTheme.typography.titleLarge) }
        Text(value, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 12.dp))
        TextButton(onClick = onPlus) { Text("+", style = MaterialTheme.typography.titleLarge) }
    }
}
