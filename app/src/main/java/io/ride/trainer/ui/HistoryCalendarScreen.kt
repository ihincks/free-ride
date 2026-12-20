package io.ride.trainer.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.ride.trainer.AppViewModel
import io.ride.trainer.data.monthGrid
import io.ride.trainer.data.ridesByDay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

private val monthFormat = DateTimeFormatter.ofPattern("MMMM yyyy")
private val selectedDayFormat = DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)

/** HIST-12, HIST-13. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryCalendarScreen(vm: AppViewModel, onOpen: (String) -> Unit, onBack: () -> Unit) {
    val rides by vm.history.rides.collectAsStateWithLifecycle()
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val thisMonth = YearMonth.from(today)
    // Saved as plain numbers so they survive the ride detail screen and configuration changes.
    var monthIndex by rememberSaveable { mutableIntStateOf(thisMonth.year * 12 + thisMonth.monthValue - 1) }
    var selectedEpochDay by rememberSaveable { mutableStateOf<Long?>(null) }
    val month = YearMonth.of(monthIndex / 12, monthIndex % 12 + 1)
    val selected = selectedEpochDay?.let(LocalDate::ofEpochDay)

    val byDay = remember(rides, zone) { ridesByDay(rides, zone) }
    val grid = remember(month) { monthGrid(month, DayOfWeek.MONDAY) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Calendar") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Back") } },
            )
        },
    ) { pad ->
        LazyColumn(
            modifier = Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { monthIndex -= 1 }) { Text("‹") }
                    Text(
                        monthFormat.format(month),
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { monthIndex += 1 }, enabled = month < thisMonth) { Text("›") }
                }
            }
            item {
                Row(Modifier.fillMaxWidth()) {
                    DayOfWeek.entries.forEach { d ->
                        Text(
                            d.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            items(grid.chunked(7)) { week ->
                Row(Modifier.fillMaxWidth()) {
                    week.forEach { day ->
                        Box(Modifier.weight(1f).aspectRatio(1f).padding(1.dp), contentAlignment = Alignment.Center) {
                            if (day != null) {
                                DayCell(
                                    day = day,
                                    hasRides = byDay.containsKey(day),
                                    isToday = day == today,
                                    isSelected = day == selected,
                                    onClick = { selectedEpochDay = day.toEpochDay() },
                                )
                            }
                        }
                    }
                }
            }
            item {
                Text(
                    selected?.let { selectedDayFormat.format(it) } ?: "Tap a day to see its rides.",
                    style = if (selected != null) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
                    color = if (selected != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            val dayRides = selected?.let { byDay[it] }.orEmpty()
            if (selected != null && dayRides.isEmpty()) {
                item {
                    Text("No rides on this day.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(dayRides, key = { it.id }) { r -> RideRow(r) { onOpen(r.id) } }
        }
    }
}

@Composable
private fun DayCell(day: LocalDate, hasRides: Boolean, isToday: Boolean, isSelected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    // Rings sit outside the fill, with a gap, so they show on filled days too.
    val ring = when {
        isSelected -> Modifier.border(2.dp, colors.onSurface, CircleShape)
        isToday -> Modifier.border(2.dp, colors.primary, CircleShape) // HIST-12
        else -> Modifier
    }
    var m = Modifier.fillMaxSize().then(ring).padding(4.dp).clip(CircleShape)
    if (hasRides) m = m.background(colors.primary) // HIST-12
    m = m.clickable(onClick = onClick) // HIST-13: any day can be selected
    Box(m, contentAlignment = Alignment.Center) {
        Text(
            day.dayOfMonth.toString(),
            style = MaterialTheme.typography.bodyLarge,
            color = if (hasRides) colors.onPrimary else colors.onSurface,
        )
    }
}
