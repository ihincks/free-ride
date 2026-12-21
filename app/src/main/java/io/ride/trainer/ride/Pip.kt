package io.ride.trainer.ride

import io.ride.trainer.data.Segment

/** RIDE-35: which value the picture-in-picture window shows, which sets its colours. */
enum class PipKind { Zone, Cadence, Resistance, HeartRate }

/**
 * RIDE-35: the window's one live value: [label] above [value] ("--" with no fresh reading). [closeness] is null
 * when it isn't compared with a target, or has no reading; while [settling] (RIDE-21) it's shown grey.
 */
data class PipReading(
    val kind: PipKind,
    val label: String,
    val value: String,
    val closeness: Closeness? = null,
    val settling: Boolean = false,
    /** The segment's zone, for [PipKind.Zone]. */
    val zone: Int? = null,
)

/**
 * RIDE-35: up to two of, in order: a zone's heart rate (with a max heart rate set), the cadence target, the
 * resistance target. With none of those, live heart rate if there is a reading, else nothing.
 */
fun pipReadings(seg: Segment?, live: LiveMetrics, maxHr: Int?, settling: Boolean): List<PipReading> {
    fun shown(v: Int?) = v?.toString() ?: "--"
    val targets = listOfNotNull(
        seg?.zone?.let { zone ->
            zoneGauge(zone, maxHr, live.heartRate)?.let {
                PipReading(PipKind.Zone, "Z$zone", shown(live.heartRate), it.closeness, settling, zone)
            }
        },
        seg?.targetCadence?.let {
            PipReading(PipKind.Cadence, "$it rpm", shown(live.cadenceRpm), cadenceGauge(it, live.cadenceRpm).closeness)
        },
        seg?.targetResistance?.let {
            PipReading(PipKind.Resistance, "R$it", shown(live.resistance), resistanceGauge(it, live.resistance).closeness)
        },
    )
    if (targets.isNotEmpty()) return targets.take(2)
    return listOfNotNull(live.heartRate?.let { PipReading(PipKind.HeartRate, "bpm", it.toString()) })
}

/** RIDE-35: the next segment, e.g. "Next · Z4 · 3 min", "Next · R40 · 3 min" or "Next · 3 min"; null with none. */
fun pipNextLine(next: Segment?): String? = next?.let {
    listOfNotNull("Next", it.zone?.let { z -> "Z$z" } ?: it.targetResistance?.let { r -> "R$r" }, shortDuration(it.durationSec))
        .joinToString(" · ")
}

/** RIDE-35, RIDE-38: the window's bottom line: "Paused", or the coaching hint (RIDE-33), or nothing. */
fun pipStatusLine(state: RideState): String? = when (state.status) {
    RideStatus.Paused -> "Paused"
    RideStatus.Running -> state.hint?.text
    else -> null
}

/** RIDE-34: the window opens by itself only while a ride is running or paused. */
fun pipAutoEnter(status: RideStatus): Boolean = status == RideStatus.Running || status == RideStatus.Paused
