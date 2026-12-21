package io.ride.trainer.ride

import io.ride.trainer.data.Segment
import io.ride.trainer.data.Zones

/** RIDE-31: what zone coaching suggests. */
enum class HintKind { Push, EaseOff, Hold }

/** RIDE-31: which knob a Push or Ease off suggests turning. */
enum class HintStep { Resistance, Cadence }

data class CoachHint(val kind: HintKind, val step: HintStep? = null) {
    val text: String
        get() = when (kind) {
            HintKind.Push -> if (step == HintStep.Cadence) "Push · pedal faster" else "Push · try +5"
            HintKind.EaseOff -> if (step == HintStep.Cadence) "Ease off · pedal slower" else "Ease off · try −5"
            HintKind.Hold -> "Hold"
        }
}

/** RIDE-30: samples the trend looks at, how many need heart rate, and how far ahead it projects. */
const val TREND_WINDOW = 20
const val TREND_MIN_READINGS = 10
const val TREND_AHEAD_SEC = 30

/** RIDE-29: no new hint this soon after a segment starts, or this close to its end. */
const val COACH_GRACE_START_SEC = 10
const val COACH_GRACE_END_SEC = 5

/** RIDE-32. */
const val COACH_STEADY_SAMPLES = 5
const val COACH_COOLDOWN_SEC = 30

/**
 * RIDE-30: heart rate projected [TREND_AHEAD_SEC] ahead from the last [TREND_WINDOW] once-a-second readings,
 * by a least-squares fit. Null with too few readings or no latest one.
 */
fun projectedHeartRate(heartRates: List<Int?>): Double? {
    val window = heartRates.takeLast(TREND_WINDOW)
    val latest = window.lastOrNull() ?: return null
    val points = window.withIndex().mapNotNull { (i, v) -> v?.let { i.toDouble() to it.toDouble() } }
    if (points.size < TREND_MIN_READINGS) return null
    val mx = points.sumOf { it.first } / points.size
    val my = points.sumOf { it.second } / points.size
    val sxx = points.sumOf { (x, _) -> (x - mx) * (x - mx) }
    val sxy = points.sumOf { (x, y) -> (x - mx) * (y - my) }
    val slope = if (sxx == 0.0) 0.0 else sxy / sxx
    return latest + TREND_AHEAD_SEC * slope
}

/** RIDE-31: the hint for [segment]'s zone right now, before steadiness (RIDE-32). [live] readings are fresh or null. */
fun zoneHint(heartRates: List<Int?>, segment: Segment, maxHr: Int, live: LiveMetrics): CoachHint? {
    val zone = segment.zone ?: return null
    val latest = heartRates.lastOrNull() ?: return null
    val projected = projectedHeartRate(heartRates) ?: return null
    val range = Zones.range(zone, maxHr)
    val lo = range.first.toDouble()
    val hi = if (zone == Zones.COUNT) Double.POSITIVE_INFINITY else range.last.toDouble()
    return when {
        projected > hi -> {
            val r = live.resistance
            CoachHint(HintKind.EaseOff, if (r != null && r <= 5) HintStep.Cadence else HintStep.Resistance)
        }
        projected < lo -> {
            val c = live.cadenceRpm
            val target = segment.targetCadence
            val slow = c != null && if (target != null) c < target - 5 else c < 70
            CoachHint(HintKind.Push, if (slow) HintStep.Cadence else HintStep.Resistance)
        }
        latest < lo || latest > hi -> CoachHint(HintKind.Hold)
        else -> null
    }
}

/** RIDE-29, RIDE-32: turns each second's [zoneHint] into the hint shown, steadily. */
class ZoneCoach {
    var hint: CoachHint? = null
        private set
    private var candidate: CoachHint? = null
    private var candidateCount = 0
    private var shownResistance: Int? = null
    private var shownCadence: Int? = null
    private var cooldownKind: HintKind? = null
    private var cooldownUntilSec = 0

    /** RIDE-29: a segment change or pause clears the hint. The cooldown (RIDE-32) carries on. */
    fun clear() {
        hint = null
        candidate = null
        candidateCount = 0
    }

    /**
     * One sample. [riddenSec] is total ridden time, for the cooldown. Returns true when a hint appeared or changed
     * to a different one, so the chime should play (RIDE-33).
     */
    fun step(
        computed: CoachHint?,
        live: LiveMetrics,
        riddenSec: Int,
        segmentElapsedSec: Int,
        segmentRemainingSec: Int,
    ): Boolean {
        val shown = hint
        if (shown != null && followed(shown, live)) {
            clear()
            cooldownKind = shown.kind
            cooldownUntilSec = riddenSec + COACH_COOLDOWN_SEC
            return false
        }
        val next = computed?.takeUnless { it.kind == cooldownKind && riddenSec < cooldownUntilSec }
        if (next == candidate) candidateCount++ else {
            candidate = next
            candidateCount = 1
        }
        if (candidateCount < COACH_STEADY_SAMPLES || next == hint) return false
        if (next == null) {
            hint = null
            return false
        }
        if (segmentElapsedSec < COACH_GRACE_START_SEC || segmentRemainingSec <= COACH_GRACE_END_SEC) return false
        hint = next
        shownResistance = live.resistance
        shownCadence = live.cadenceRpm
        return true
    }

    /** RIDE-32: the rider turned the knob, or changed cadence, the way [h] suggested. */
    private fun followed(h: CoachHint, live: LiveMetrics): Boolean {
        val sign = when (h.kind) {
            HintKind.Push -> 1
            HintKind.EaseOff -> -1
            HintKind.Hold -> return false
        }
        return when (h.step) {
            HintStep.Cadence -> moved(shownCadence, live.cadenceRpm, sign, 5)
            else -> moved(shownResistance, live.resistance, sign, 3)
        }
    }

    private fun moved(from: Int?, to: Int?, sign: Int, by: Int) =
        from != null && to != null && (to - from) * sign >= by
}
