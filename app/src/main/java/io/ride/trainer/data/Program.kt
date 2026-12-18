package io.ride.trainer.data

import kotlinx.serialization.Serializable
import java.util.UUID

/**
 * One block of a workout. Every target is optional: the C6 can't be driven by the app,
 * so targets are guidance shown to the rider.
 */
@Serializable
data class Segment(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val durationSec: Int = 60,
    /** Console resistance level, 0–100 on the C6. */
    val targetResistance: Int? = null,
    val targetCadence: Int? = null,
    val targetPower: Int? = null,
)

@Serializable
data class Program(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "New program",
    val segments: List<Segment> = emptyList(),
) {
    val totalSec: Int get() = segments.sumOf { it.durationSec }
}

fun formatDuration(totalSec: Int): String {
    val s = totalSec.coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
}
