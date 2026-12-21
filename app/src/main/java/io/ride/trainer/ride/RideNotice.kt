package io.ride.trainer.ride

import io.ride.trainer.data.Segment

/**
 * RIDE-40: what the ride's notification shows. [chronoOffsetMs], while running, is where its chronometer points,
 * relative to now: ahead to the segment's end, counting down, or back to the ride's start in a free ride.
 */
data class RideNotice(
    val title: String,
    val text: String?,
    val chronoOffsetMs: Long?,
    val countDown: Boolean,
    val paused: Boolean,
)

/** RIDE-40: the segment's zone and targets, e.g. "Z3 · R30 · 85 rpm"; null with none. */
fun segmentTargets(seg: Segment): String? = listOfNotNull(
    seg.zone?.let { "Z$it" },
    seg.targetResistance?.let { "R$it" },
    seg.targetCadence?.let { "$it rpm" },
    seg.targetPower?.let { "$it W" },
).joinToString(" · ").ifEmpty { null }

fun rideNotice(state: RideState): RideNotice {
    val title = state.workout?.name ?: FREE_RIDE_NAME
    val paused = state.status == RideStatus.Paused
    val seg = state.segment
    val text = if (paused) "Paused" else seg?.let(::segmentTargets)
    val offset = when {
        paused -> null
        seg != null -> (seg.durationSec * 1000L - state.segmentElapsedMs).coerceAtLeast(0)
        else -> -state.totalElapsedMs
    }
    return RideNotice(title, text, offset, countDown = seg != null, paused = paused)
}

/** RIDE-40: the notification only changes with these, so it's only posted again when one of them does. */
fun rideNoticeKey(state: RideState): Triple<RideStatus, Int, String?> =
    Triple(state.status, state.segmentIndex, state.workout?.id)

/** RIDE-39: the ride service runs while a ride is running or paused. */
fun rideServiceOn(status: RideStatus): Boolean = status == RideStatus.Running || status == RideStatus.Paused

/** RIDE-41: the CPU is kept awake only while a ride is running. */
fun holdWakeLock(status: RideStatus): Boolean = status == RideStatus.Running
