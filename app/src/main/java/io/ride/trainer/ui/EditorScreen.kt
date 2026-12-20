package io.ride.trainer.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.ride.trainer.data.Workout
import io.ride.trainer.data.Segment
import io.ride.trainer.data.Zones
import io.ride.trainer.data.formatDuration
import java.util.UUID

/** Text-field state for one segment; converted to a [Segment] on save. */
private data class SegmentDraft(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val min: String = "1",
    val sec: String = "0",
    val resistance: String = "",
    val cadence: String = "",
    val power: String = "",
    /** PROG-20: effort zone 1–5, or null. */
    val zone: Int? = null,
) {
    val durationSec: Int get() = (min.toIntOrNull() ?: 0) * 60 + (sec.toIntOrNull() ?: 0)

    fun toSegment() = Segment(
        id = id,
        name = name.trim(),
        durationSec = durationSec,
        targetResistance = resistance.toIntOrNull()?.coerceIn(0, 100),
        targetCadence = cadence.toIntOrNull(),
        targetPower = power.toIntOrNull(),
        zone = zone,
    )

    companion object {
        fun from(s: Segment) = SegmentDraft(
            id = s.id,
            name = s.name,
            min = (s.durationSec / 60).toString(),
            sec = (s.durationSec % 60).toString(),
            resistance = s.targetResistance?.toString() ?: "",
            cadence = s.targetCadence?.toString() ?: "",
            power = s.targetPower?.toString() ?: "",
            zone = s.zone,
        )
    }
}

/** PROG-14, PROG-20: a new workout's one warm-up segment. */
fun newWorkout() = Workout(segments = listOf(Segment(name = "Warm-up", durationSec = 300, zone = 1, targetResistance = 20, targetCadence = 85)))

/** PROG-10 to PROG-13, PROG-20. Edits [existing], or a new workout if null; [onSave] keeps it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(existing: Workout?, onSave: (Workout) -> Unit, onDone: () -> Unit) {
    val original = remember(existing) { existing ?: newWorkout() }
    var name by remember { mutableStateOf(original.name) }
    val drafts = remember { mutableStateListOf<SegmentDraft>().apply { addAll(original.segments.map(SegmentDraft::from)) } }
    var dirty by remember { mutableStateOf(existing == null) }
    var confirmDiscard by remember { mutableStateOf(false) }

    fun edit(i: Int, f: (SegmentDraft) -> SegmentDraft) {
        drafts[i] = f(drafts[i]); dirty = true
    }

    val valid = name.isNotBlank() && drafts.isNotEmpty() && drafts.all { it.durationSec > 0 }

    fun save() {
        onSave(original.copy(name = name.trim(), segments = drafts.map { it.toSegment() }))
        onDone()
    }

    BackHandler(enabled = dirty) { confirmDiscard = true }

    Scaffold(
        topBar = {
            // LOOK-11: the skyline behind the title bar.
            ForestHeader(skyline = 8.dp) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                    windowInsets = WindowInsets(0, 0, 0, 0),
                    title = { Text(if (existing == null) "New workout" else "Edit workout") },
                    navigationIcon = { TextButton(onClick = { if (dirty) confirmDiscard = true else onDone() }) { Text("Cancel") } },
                    actions = { Button(onClick = ::save, enabled = valid) { Text("Save") } },
                )
            }
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; dirty = true },
                    label = { Text("Workout name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                Text(
                    "Total ${formatDuration(drafts.sumOf { it.durationSec })} · leave a target blank to skip it",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            itemsIndexed(drafts, key = { _, d -> d.id }) { i, d ->
                SegmentCard(
                    index = i,
                    draft = d,
                    isFirst = i == 0,
                    isLast = i == drafts.lastIndex,
                    onChange = { f -> edit(i, f) },
                    onMoveUp = { drafts.add(i - 1, drafts.removeAt(i)); dirty = true },
                    onMoveDown = { drafts.add(i + 1, drafts.removeAt(i)); dirty = true },
                    onDuplicate = { drafts.add(i + 1, d.copy(id = UUID.randomUUID().toString())); dirty = true },
                    onDelete = { drafts.removeAt(i); dirty = true },
                )
            }
            item {
                OutlinedButton(
                    onClick = {
                        // PROG-11, PROG-20: new segments copy the last one's zone and targets: usually what you want next.
                        val last = drafts.lastOrNull()
                        drafts.add(last?.copy(id = UUID.randomUUID().toString(), name = "") ?: SegmentDraft())
                        dirty = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Add segment") }
            }
        }
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text("Discard changes?") },
            confirmButton = { DialogButton("Discard") { confirmDiscard = false; onDone() } },
            dismissButton = {
                if (valid) DialogButton("Save") { confirmDiscard = false; save() }
                else DialogButton("Keep editing") { confirmDiscard = false }
            },
        )
    }
}

@Composable
private fun SegmentCard(
    index: Int,
    draft: SegmentDraft,
    isFirst: Boolean,
    isLast: Boolean,
    onChange: ((SegmentDraft) -> SegmentDraft) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    RideCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${index + 1}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(end = 12.dp))
                OutlinedTextField(
                    value = draft.name,
                    onValueChange = { v -> onChange { it.copy(name = v) } },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField("Minutes", draft.min, Modifier.weight(1f)) { v -> onChange { it.copy(min = v) } }
                NumberField("Seconds", draft.sec, Modifier.weight(1f), isError = draft.durationSec <= 0) { v -> onChange { it.copy(sec = v) } }
            }
            ZonePicker(draft.zone) { z -> onChange { it.copy(zone = z) } }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField("Resistance hint", draft.resistance, Modifier.weight(1f)) { v -> onChange { it.copy(resistance = v) } }
                NumberField("RPM hint", draft.cadence, Modifier.weight(1f)) { v -> onChange { it.copy(cadence = v) } }
                NumberField("Watts", draft.power, Modifier.weight(1f)) { v -> onChange { it.copy(power = v) } }
            }
            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = onMoveUp, enabled = !isFirst) { Text("↑") }
                TextButton(onClick = onMoveDown, enabled = !isLast) { Text("↓") }
                TextButton(onClick = onDuplicate) { Text("Duplicate") }
                TextButton(onClick = onDelete) { Text("Delete") }
            }
        }
    }
}

/** PROG-20: none, or zones 1–5 in their colours, with the chosen zone's name and feel below. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ZonePicker(zone: Int?, onZone: (Int?) -> Unit) {
    val options = listOf<Int?>(null) + Zones.all.toList()
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Effort", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            options.forEachIndexed { i, z ->
                SegmentedButton(
                    selected = zone == z,
                    onClick = { onZone(z) },
                    shape = SegmentedButtonDefaults.itemShape(i, options.size),
                    icon = {},
                    colors = if (z == null) SegmentedButtonDefaults.colors()
                    else SegmentedButtonDefaults.colors(activeContainerColor = ZoneColors.of(z), activeContentColor = Palette.background),
                ) { Text(z?.toString() ?: "–", maxLines = 1) }
            }
        }
        Text(
            zone?.let { "${Zones.label(it)}: ${Zones.feel(it).replaceFirstChar { c -> c.lowercase() }}" } ?: "No effort target",
            style = MaterialTheme.typography.bodySmall,
            color = zone?.let { ZoneColors.of(it) } ?: MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun NumberField(
    label: String,
    value: String,
    modifier: Modifier,
    isError: Boolean = false,
    onValue: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { v -> if (v.length <= 4 && v.all(Char::isDigit)) onValue(v) },
        label = { Text(label, maxLines = 1) },
        singleLine = true,
        isError = isError,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
    )
}
