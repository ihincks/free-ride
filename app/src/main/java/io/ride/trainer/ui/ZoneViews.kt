package io.ride.trainer.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.ride.trainer.data.Segment
import io.ride.trainer.data.Zones
import io.ride.trainer.data.formatTotal

/**
 * LOOK-14: a thin rounded bar split into parts with lengths proportional to [parts]' first values,
 * coloured by their zone (Line for none).
 */
@Composable
private fun SplitBar(parts: List<Pair<Int, Int?>>, modifier: Modifier, height: Dp) {
    Canvas(modifier.fillMaxWidth().height(height)) {
        val total = parts.sumOf { it.first }.takeIf { it > 0 } ?: return@Canvas
        val r = size.height / 2
        val clip = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(r, r))) }
        clipPath(clip) {
            var x = 0f
            parts.forEach { (len, zone) ->
                val w = len.toFloat() / total * size.width
                drawRect(ZoneColors.of(zone), topLeft = Offset(x, 0f), size = Size(w, size.height))
                x += w
            }
        }
    }
}

/** LOOK-14: a workout's shape, one part per segment. */
@Composable
fun ZoneBar(segments: List<Segment>, modifier: Modifier = Modifier) {
    SplitBar(segments.map { it.durationSec to it.zone }, modifier, 6.dp)
}

/** A small dot in a zone's colour. */
@Composable
fun ZoneDot(zone: Int?, modifier: Modifier = Modifier) {
    Canvas(modifier.size(10.dp)) { drawCircle(ZoneColors.of(zone)) }
}

/** RIDE-22: time in each zone as a split bar, with minutes under each zone that has any. */
@Composable
fun TimeInZones(zoneSec: List<Int>, modifier: Modifier = Modifier) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SplitBar(zoneSec.mapIndexed { i, s -> s to i + 1 }, Modifier, 10.dp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Zones.all.forEach { z ->
                val min = (zoneSec.getOrElse(z - 1) { 0 } + 30) / 60
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ZoneDot(z)
                    Text(
                        " Z$z ${min}m",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (min > 0) MaterialTheme.colorScheme.onSurface else muted,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** STAT-4: summed time in each zone as a split bar, with each zone's time and share of the total under it. */
@Composable
fun ZoneTotals(zoneSec: List<Int>, modifier: Modifier = Modifier) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val total = zoneSec.sum()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SplitBar(zoneSec.mapIndexed { i, s -> s to i + 1 }, Modifier, 10.dp)
        Zones.all.forEach { z ->
            val sec = zoneSec.getOrElse(z - 1) { 0 }
            val pct = if (total > 0) (sec * 100 + total / 2) / total else 0
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                ZoneDot(z)
                Text(" Z$z", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                Text(
                    "${formatTotal(sec)} · $pct%",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (sec > 0) MaterialTheme.colorScheme.onSurface else muted,
                )
            }
        }
    }
}
