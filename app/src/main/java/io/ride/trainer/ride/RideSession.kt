package io.ride.trainer.ride

import android.os.SystemClock
import io.ride.trainer.data.Program
import io.ride.trainer.data.Segment
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.roundToInt

/** What the rider sees right now, combined from the bike and the watch. */
data class LiveMetrics(
    val powerW: Int? = null,
    val cadenceRpm: Int? = null,
    val resistance: Int? = null,
    val heartRate: Int? = null,
    /** "Watch" or "Bike", whichever heart rate is being shown. */
    val heartRateSource: String? = null,
    val kcal: Int? = null,
)

enum class RideStatus { Idle, Running, Paused, Finished }

data class RideState(
    val program: Program? = null,
    val status: RideStatus = RideStatus.Idle,
    val segmentIndex: Int = 0,
    val segmentElapsedMs: Long = 0,
    val totalElapsedMs: Long = 0,
) {
    val segment: Segment? get() = program?.segments?.getOrNull(segmentIndex)
    val nextSegment: Segment? get() = program?.segments?.getOrNull(segmentIndex + 1)
    val segmentRemainingSec: Int
        get() = segment?.let { max(0, it.durationSec - (segmentElapsedMs / 1000).toInt()) } ?: 0
    val programRemainingSec: Int
        get() = program?.let { p ->
            p.segments.drop(segmentIndex + 1).sumOf { it.durationSec } + segmentRemainingSec
        } ?: 0
    val progress: Float
        get() = program?.totalSec?.takeIf { it > 0 }?.let { (totalElapsedMs / 1000f / it).coerceIn(0f, 1f) } ?: 0f
}

data class RideSummary(
    val programName: String,
    val durationSec: Int,
    val avgPower: Int?,
    val maxPower: Int?,
    val avgCadence: Int?,
    val avgHeartRate: Int?,
    val maxHeartRate: Int?,
    val kcal: Int?,
)

/**
 * Runs a program (or a free ride with no program): advances segments on a wall-clock
 * timer, beeps on transitions, and accumulates once-a-second samples for the summary.
 */
class RideSession(
    private val scope: CoroutineScope,
    private val metrics: () -> LiveMetrics,
    private val cues: Cues,
) {
    interface Cues {
        fun countdown()
        fun segmentChange()
        fun finished()
    }

    private val _state = MutableStateFlow(RideState())
    val state: StateFlow<RideState> = _state.asStateFlow()
    private val _summary = MutableStateFlow<RideSummary?>(null)
    val summary: StateFlow<RideSummary?> = _summary.asStateFlow()

    private var job: Job? = null
    private var lastTick = 0L
    private var lastSampleSec = -1L
    private var lastCountdownSec = -1
    private var startKcal: Int? = null
    private val stats = Stats()

    fun start(program: Program?) {
        job?.cancel()
        stats.reset()
        _summary.value = null
        lastSampleSec = -1
        lastCountdownSec = -1
        startKcal = metrics().kcal
        _state.value = RideState(program = program?.takeIf { it.segments.isNotEmpty() }, status = RideStatus.Running)
        lastTick = SystemClock.elapsedRealtime()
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
            _state.value = _state.value.copy(status = RideStatus.Paused)
        }
    }

    fun resume() {
        if (_state.value.status == RideStatus.Paused) {
            lastTick = SystemClock.elapsedRealtime()
            _state.value = _state.value.copy(status = RideStatus.Running)
        }
    }

    fun skipSegment() {
        val s = _state.value
        val p = s.program ?: return
        if (s.segmentIndex + 1 >= p.segments.size) finish()
        else {
            // Count only the time actually ridden, so totals stay honest.
            _state.value = s.copy(segmentIndex = s.segmentIndex + 1, segmentElapsedMs = 0)
            lastCountdownSec = -1
            cues.segmentChange()
        }
    }

    fun stop() = finish()

    fun dismissSummary() {
        _summary.value = null
        _state.value = RideState()
    }

    private fun tick() {
        val now = SystemClock.elapsedRealtime()
        val dt = now - lastTick
        lastTick = now
        var s = _state.value
        if (s.status != RideStatus.Running) return

        s = s.copy(segmentElapsedMs = s.segmentElapsedMs + dt, totalElapsedMs = s.totalElapsedMs + dt)

        val totalSec = s.totalElapsedMs / 1000
        if (totalSec != lastSampleSec) {
            lastSampleSec = totalSec
            stats.add(metrics())
        }

        val program = s.program
        if (program != null) {
            var seg = program.segments[s.segmentIndex]
            if (s.segmentElapsedMs >= seg.durationSec * 1000L) {
                if (s.segmentIndex + 1 >= program.segments.size) {
                    _state.value = s
                    finish()
                    return
                }
                val overflow = s.segmentElapsedMs - seg.durationSec * 1000L
                s = s.copy(segmentIndex = s.segmentIndex + 1, segmentElapsedMs = overflow)
                seg = program.segments[s.segmentIndex]
                lastCountdownSec = -1
                cues.segmentChange()
            }
            val remaining = seg.durationSec - (s.segmentElapsedMs / 1000).toInt()
            if (remaining in 1..3 && remaining != lastCountdownSec && seg.durationSec > 5) {
                lastCountdownSec = remaining
                cues.countdown()
            }
        }
        _state.value = s
    }

    private fun finish() {
        job?.cancel()
        job = null
        val s = _state.value
        if (s.status == RideStatus.Idle || s.status == RideStatus.Finished) return
        _state.value = s.copy(status = RideStatus.Finished)
        val endKcal = metrics().kcal
        _summary.value = RideSummary(
            programName = s.program?.name ?: "Free ride",
            durationSec = (s.totalElapsedMs / 1000).toInt(),
            avgPower = stats.power.avg,
            maxPower = stats.power.max,
            avgCadence = stats.cadence.avg,
            avgHeartRate = stats.hr.avg,
            maxHeartRate = stats.hr.max,
            kcal = if (endKcal != null) endKcal - (startKcal ?: 0) else null,
        )
        cues.finished()
    }

    private class Stats {
        class Acc {
            private var sum = 0L
            private var n = 0
            var max: Int? = null
                private set
            fun add(v: Int?) {
                if (v == null) return
                sum += v; n++
                max = max(max ?: v, v)
            }
            val avg: Int? get() = if (n == 0) null else (sum.toDouble() / n).roundToInt()
            fun reset() { sum = 0; n = 0; max = null }
        }

        val power = Acc()
        val cadence = Acc()
        val hr = Acc()

        fun add(m: LiveMetrics) {
            power.add(m.powerW)
            // Only average cadence while pedaling, so coasting doesn't drag it down.
            cadence.add(m.cadenceRpm?.takeIf { it > 0 })
            hr.add(m.heartRate)
        }

        fun reset() { power.reset(); cadence.reset(); hr.reset() }
    }
}
