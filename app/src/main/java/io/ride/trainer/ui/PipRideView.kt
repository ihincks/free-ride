package io.ride.trainer.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.ride.trainer.data.formatDuration
import io.ride.trainer.ride.LiveMetrics
import io.ride.trainer.ride.PipKind
import io.ride.trainer.ride.RideRecord
import io.ride.trainer.ride.RideState
import io.ride.trainer.ride.RideStatus
import io.ride.trainer.ride.HintKind
import io.ride.trainer.ride.PipReading
import io.ride.trainer.ride.pipNextLine
import io.ride.trainer.ride.pipReadings
import io.ride.trainer.ride.pipStatusLine

/**
 * RIDE-35: the ride in the picture-in-picture window: the countdown on the left, one live value on the right,
 * and "Paused" or the coaching hint along the bottom. RIDE-38: "Done" once the ride has finished.
 */
@Composable
internal fun PipRideView(state: RideState, live: LiveMetrics, maxHr: Int?, finished: RideRecord?) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (finished != null) {
                FitText("Done", Modifier.weight(1f).fillMaxWidth(), color = MaterialTheme.colorScheme.primary, align = Alignment.Center)
                FitText(
                    formatDuration(finished.summary.durationSec), Modifier.weight(0.6f).fillMaxWidth(),
                    color = muted, weight = FontWeight.SemiBold, align = Alignment.Center,
                )
                return@Column
            }

            val seg = state.segment
            val readings = pipReadings(seg, live, maxHr, state.zoneSettling)
            Row(
                Modifier.weight(1f).fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(Modifier.weight(1.4f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)) {
                    if (seg == null) {
                        FitText(formatDuration((state.totalElapsedMs / 1000).toInt()), Modifier.weight(1f).fillMaxWidth())
                    } else {
                        val urgent = state.segmentRemainingSec <= 3
                        FitText(
                            formatDuration(state.segmentRemainingSec), Modifier.weight(1f).fillMaxWidth(),
                            color = if (urgent) TargetColors.near else Color.Unspecified,
                        )
                        val durMs = seg.durationSec * 1000f
                        ProgressBar(
                            if (durMs > 0) (1f - state.segmentElapsedMs / durMs).coerceIn(0f, 1f) else 0f,
                            when {
                                urgent -> TargetColors.near
                                seg.zone != null -> ZoneColors.of(seg.zone)
                                else -> MaterialTheme.colorScheme.primary
                            },
                        )
                    }
                }
                if (readings.isNotEmpty()) {
                    Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (readings.size == 1) {
                            val r = readings[0]
                            FitText(r.label, Modifier.weight(0.45f).fillMaxWidth(), color = labelColor(r, muted), weight = FontWeight.SemiBold, align = Alignment.CenterEnd)
                            FitText(r.value, Modifier.weight(1f).fillMaxWidth(), color = valueColor(r, muted), align = Alignment.CenterEnd)
                        } else {
                            // Two values, one above the other, each with its label to its left.
                            readings.forEach { r ->
                                Row(Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    FitText(r.label, Modifier.weight(0.8f).fillMaxHeight(0.6f), color = labelColor(r, muted), weight = FontWeight.SemiBold)
                                    FitText(r.value, Modifier.weight(1f).fillMaxHeight(), color = valueColor(r, muted), align = Alignment.CenterEnd)
                                }
                            }
                        }
                    }
                }
            }
            val status = pipStatusLine(state)
            val next = pipNextLine(state.nextSegment)
            if (status != null || next != null) {
                Row(Modifier.height(18.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val hold = state.status == RideStatus.Paused || state.hint?.kind == HintKind.Hold
                    FitText(
                        status ?: "", Modifier.weight(1f).fillMaxHeight(),
                        color = if (hold) muted else TargetColors.near, maxSize = 16.sp, weight = FontWeight.SemiBold,
                    )
                    if (next != null) {
                        FitText(next, Modifier.weight(1f).fillMaxHeight(), color = muted, maxSize = 16.sp, weight = FontWeight.SemiBold, align = Alignment.CenterEnd)
                    }
                }
            }
        }
    }
}

@Composable
private fun labelColor(r: PipReading, muted: Color): Color = when (r.kind) {
    PipKind.Zone -> ZoneColors.of(r.zone)
    PipKind.Cadence -> chartPalette().cadence
    PipKind.Resistance -> chartPalette().resistance
    PipKind.HeartRate -> muted
}

private fun valueColor(r: PipReading, muted: Color): Color = when {
    r.settling || r.value == "--" -> muted
    else -> r.closeness?.let(::closenessColor) ?: Color.Unspecified
}
