package io.ride.trainer.data

import kotlinx.serialization.Serializable
import java.util.UUID

/**
 * One block of a workout (PROG-2). Every target is optional: the C6 can't be driven by the app,
 * so targets are guidance shown to the rider. [zone] is the main target (PROG-16); resistance
 * and cadence are hints for how to reach it on the bike.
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
    /** Effort zone 1–5 (HR-9), or null for none. */
    val zone: Int? = null,
)

/** A timed list of segments (PROG-1). Called a "program" before 2026-12-20; JSON field names are unchanged. */
@Serializable
data class Workout(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "New workout",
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
