package io.ride.trainer.data

import kotlin.math.roundToInt

/** HR-9: the five effort zones, as a share of max heart rate, with plain names. */
object Zones {
    const val COUNT = 5
    const val MIN_MAX_HR = 100
    const val MAX_MAX_HR = 230

    private val lowerPct = listOf(50, 60, 70, 80, 90)
    private val names = listOf("Very easy", "Easy", "Steady", "Hard", "Very hard")
    private val feels = listOf(
        "Barely working; for warming up and recovering",
        "Comfortable; you could chat all day",
        "Working; you can talk in short sentences",
        "Tough but sustainable; a few words at a time",
        "Short efforts only; you can't talk",
    )

    val all: IntRange = 1..COUNT

    fun name(zone: Int): String = names[zone - 1]
    fun feel(zone: Int): String = feels[zone - 1]

    /** "3 · Steady". */
    fun label(zone: Int): String = "$zone · ${name(zone)}"

    /** Lowest bpm in [zone], rounded to whole bpm. */
    fun lowerBpm(zone: Int, maxHr: Int): Int = (lowerPct[zone - 1] * maxHr / 100.0).roundToInt()

    /** HR-9: [zone]'s bpm range. Zone 5 has no top; its range ends at [maxHr] for drawing (RIDE-24). */
    fun range(zone: Int, maxHr: Int): IntRange {
        val lo = lowerBpm(zone, maxHr)
        val hi = if (zone < COUNT) lowerBpm(zone + 1, maxHr) - 1 else maxOf(lo, maxHr)
        return lo..hi
    }

    /** "133–151 bpm", or "171+ bpm" for zone 5. */
    fun rangeText(zone: Int, maxHr: Int): String {
        val r = range(zone, maxHr)
        return if (zone == COUNT) "${r.first}+ bpm" else "${r.first}–${r.last} bpm"
    }

    /** HR-9: the zone [bpm] is in, or 0 below zone 1. */
    fun of(bpm: Int, maxHr: Int): Int = all.lastOrNull { bpm >= lowerBpm(it, maxHr) } ?: 0

    fun isValidMaxHr(bpm: Int): Boolean = bpm in MIN_MAX_HR..MAX_MAX_HR

    /** The workout's hardest zone, or null if it has none (HIST-18). */
    fun hardest(segments: List<Segment>): Int? = segments.mapNotNull { it.zone }.maxOrNull()
}

/**
 * HR-10: the highest heart rate held for [window] seconds: the best, over every run of [window] consecutive
 * readings with no gaps, of that run's lowest reading. Null if no run is long enough.
 */
fun heldMaxHeartRate(heartRate: List<Int?>, window: Int = 10): Int? {
    var best: Int? = null
    val run = ArrayDeque<Int>()
    for (v in heartRate) {
        if (v == null || v <= 0) {
            run.clear()
            continue
        }
        run.addLast(v)
        if (run.size > window) run.removeFirst()
        if (run.size == window) {
            val low = run.min()
            if (best == null || low > best) best = low
        }
    }
    return best
}
