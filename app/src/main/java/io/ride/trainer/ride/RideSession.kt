package io.ride.trainer.ride

import android.os.SystemClock
import io.ride.trainer.data.Workout
import io.ride.trainer.data.Segment
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.max
import kotlin.math.min

/** What the rider sees right now, combined from the bike and the heart-rate sensor (mergeLive). */
data class LiveMetrics(
    val powerW: Int? = null,
    val cadenceRpm: Int? = null,
    val resistance: Int? = null,
    val heartRate: Int? = null,
    /** "Sensor" or "Bike", whichever heart rate is being shown (HR-5). */
    val heartRateSource: String? = null,
    val kcal: Int? = null,
)

/** RIDE-21. */
const val ZONE_SETTLE_MS = 45_000L

/** RIDE-20: what a ride with no workout is called. */
const val FREE_RIDE_NAME = "Just ride"

enum class RideStatus { Idle, Running, Paused, Finished }

data class RideState(
    val workout: Workout? = null,
    /** RIDE-20: the plan day being ridden, if any. */
    val plan: PlanRef? = null,
    val status: RideStatus = RideStatus.Idle,
    val segmentIndex: Int = 0,
    val segmentElapsedMs: Long = 0,
    val totalElapsedMs: Long = 0,
    /** RIDE-29: the zone-coaching hint showing, if any. */
    val hint: CoachHint? = null,
) {
    val segment: Segment? get() = workout?.segments?.getOrNull(segmentIndex)
    val nextSegment: Segment? get() = workout?.segments?.getOrNull(segmentIndex + 1)
    val segmentRemainingSec: Int
        get() = segment?.let { max(0, it.durationSec - (segmentElapsedMs / 1000).toInt()) } ?: 0
    val workoutRemainingSec: Int
        get() = workout?.let { p ->
            p.segments.drop(segmentIndex + 1).sumOf { it.durationSec } + segmentRemainingSec
        } ?: 0
    /**
     * RIDE-21: heart rate lags, so no zone arrow for the first [ZONE_SETTLE_MS] of a segment whose zone
     * differs from the previous segment's.
     */
    val zoneSettling: Boolean
        get() {
            val zone = segment?.zone ?: return false
            val prev = workout?.segments?.getOrNull(segmentIndex - 1)?.zone
            return prev != zone && segmentElapsedMs < ZONE_SETTLE_MS
        }
    val progress: Float
        get() = workout?.totalSec?.takeIf { it > 0 }?.let { (totalElapsedMs / 1000f / it).coerceIn(0f, 1f) } ?: 0f

    /**
     * Position on the shared time axis (RIDE-19): program time in a program ride, ridden time in a
     * free ride.
     */
    val positionMs: Long
        get() {
            val p = workout ?: return totalElapsedMs
            val before = p.segments.take(segmentIndex).sumOf { it.durationSec } * 1000L
            return before + min(segmentElapsedMs, (segment?.durationSec ?: 0) * 1000L)
        }
}

/**
 * Runs a program (or a free ride with no program): advances segments on a monotonic
 * timer, beeps on transitions, and records once-a-second samples for the charts and summary.
 * A finished ride is handed to [onFinished] to be saved (HIST-1).
 */
class RideSession(
    private val scope: CoroutineScope,
    private val metrics: () -> LiveMetrics,
    private val cues: Cues,
    private val onFinished: (RideRecord, RideTrack) -> Unit = { _, _ -> },
    private val clock: () -> Long = { SystemClock.elapsedRealtime() },
    private val wallClock: () -> Long = { System.currentTimeMillis() },
    /** HR-8: the rider's max heart rate, for time in zone (RIDE-22). */
    private val maxHr: () -> Int? = { null },
) {
    interface Cues {
        fun countdown()
        fun segmentChange()
        fun finished()
        /** RIDE-33: a zone-coaching hint appeared or changed. */
        fun coachHint() {}
    }

    private val _state = MutableStateFlow(RideState())
    val state: StateFlow<RideState> = _state.asStateFlow()
    /** The finished ride, while its summary is showing. */
    private val _summary = MutableStateFlow<RideRecord?>(null)
    val summary: StateFlow<RideRecord?> = _summary.asStateFlow()
    private val _samples = MutableStateFlow<List<RideSample>>(emptyList())
    val samples: StateFlow<List<RideSample>> = _samples.asStateFlow()

    private var job: Job? = null
    private var lastTick = 0L
    private var lastSampleSec = -1L
    private var lastCountdownSec = -1
    private var startKcal: Int? = null
    private var startedAt = 0L
    private var coach = ZoneCoach()

    fun start(workout: Workout?, plan: PlanRef? = null) {
        job?.cancel()
        _samples.value = emptyList()
        _summary.value = null
        startedAt = wallClock()
        lastSampleSec = -1
        lastCountdownSec = -1
        coach = ZoneCoach()
        startKcal = metrics().kcal
        _state.value = RideState(
            workout = workout?.takeIf { it.segments.isNotEmpty() },
            plan = plan.takeIf { workout != null },
            status = RideStatus.Running,
        )
        lastTick = clock()
        job = scope.launch {
            while (isActive) {
                tick()
                delay(200)
            }
        }
    }

    fun pause() {
        if (_state.value.status == RideStatus.Running) {
            tick()
            coach.clear() // RIDE-29
            _state.value = _state.value.copy(status = RideStatus.Paused, hint = null)
        }
    }

    fun resume() {
        if (_state.value.status == RideStatus.Paused) {
            lastTick = clock()
            _state.value = _state.value.copy(status = RideStatus.Running)
        }
    }

    fun stop() = finish()

    fun dismissSummary() {
        _summary.value = null
        _samples.value = emptyList()
        _state.value = RideState()
    }

    /** Advances the ride to now; internal so tests can step it without pausing. */
    internal fun tick() {
        val now = clock()
        val dt = now - lastTick
        lastTick = now
        var s = _state.value
        if (s.status != RideStatus.Running) return

        s = s.copy(segmentElapsedMs = s.segmentElapsedMs + dt, totalElapsedMs = s.totalElapsedMs + dt)

        val totalSec = s.totalElapsedMs / 1000
        var sampled: LiveMetrics? = null
        if (totalSec != lastSampleSec) {
            lastSampleSec = totalSec
            val m = metrics()
            sampled = m
            _samples.value += RideSample(
                posSec = (s.positionMs / 1000).toInt(),
                powerW = m.powerW,
                cadenceRpm = m.cadenceRpm,
                resistance = m.resistance,
                heartRate = m.heartRate,
            )
        }

        val workout = s.workout
        if (workout != null) {
            var seg = workout.segments[s.segmentIndex]
            if (s.segmentElapsedMs >= seg.durationSec * 1000L) {
                if (s.segmentIndex + 1 >= workout.segments.size) {
                    _state.value = s
                    finish()
                    return
                }
                val overflow = s.segmentElapsedMs - seg.durationSec * 1000L
                s = s.copy(segmentIndex = s.segmentIndex + 1, segmentElapsedMs = overflow)
                seg = workout.segments[s.segmentIndex]
                lastCountdownSec = -1
                coach.clear() // RIDE-29
                s = s.copy(hint = null)
                cues.segmentChange()
            }
            val remaining = seg.durationSec - (s.segmentElapsedMs / 1000).toInt()
            if (remaining in 1..3 && remaining != lastCountdownSec && seg.durationSec > 5) {
                lastCountdownSec = remaining
                cues.countdown()
            }
            if (sampled != null) s = coachStep(s, seg, sampled)
        }
        _state.value = s
    }

    /** RIDE-29 to RIDE-33: one second of zone coaching. */
    private fun coachStep(s: RideState, seg: Segment, live: LiveMetrics): RideState {
        val maxHr = maxHr()
        val computed = if (seg.zone != null && maxHr != null) {
            zoneHint(_samples.value.takeLast(TREND_WINDOW).map { it.heartRate }, seg, maxHr, live)
        } else null
        val chime = coach.step(
            computed, live,
            riddenSec = (s.totalElapsedMs / 1000).toInt(),
            segmentElapsedSec = (s.segmentElapsedMs / 1000).toInt(),
            segmentRemainingSec = s.segmentRemainingSec,
        )
        if (chime) cues.coachHint()
        return s.copy(hint = coach.hint.takeIf { seg.zone != null && maxHr != null })
    }

    private fun finish() {
        job?.cancel()
        job = null
        val s = _state.value
        if (s.status == RideStatus.Idle || s.status == RideStatus.Finished) return
        _state.value = s.copy(status = RideStatus.Finished, hint = null)
        val endKcal = metrics().kcal
        val durationSec = (s.totalElapsedMs / 1000).toInt()
        val samples = _samples.value
        val record = RideRecord(
            id = UUID.randomUUID().toString(),
            startedAt = startedAt,
            workoutId = s.workout?.id,
            plan = s.plan,
            summary = summarize(
                workoutName = s.workout?.name ?: FREE_RIDE_NAME,
                durationSec = durationSec,
                samples = samples,
                kcal = if (endKcal != null) endKcal - (startKcal ?: 0) else null,
                segments = s.workout?.segments.orEmpty(),
                maxHr = maxHr(),
            ),
        )
        _summary.value = record
        // HIST-1: save anything with at least a second ridden.
        if (durationSec >= 1) onFinished(record, RideTrack.of(s.workout?.segments.orEmpty(), samples))
        cues.finished()
    }
}
