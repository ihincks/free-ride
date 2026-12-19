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

    /**
     * Position on the shared time axis (RIDE-19): program time in a program ride, ridden time in a
     * free ride.
     */
    val positionMs: Long
        get() {
            val p = program ?: return totalElapsedMs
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
) {
    interface Cues {
        fun countdown()
        fun segmentChange()
        fun finished()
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

    fun start(program: Program?) {
        job?.cancel()
        _samples.value = emptyList()
        _summary.value = null
        startedAt = wallClock()
        lastSampleSec = -1
        lastCountdownSec = -1
        startKcal = metrics().kcal
        _state.value = RideState(program = program?.takeIf { it.segments.isNotEmpty() }, status = RideStatus.Running)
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
            _state.value = _state.value.copy(status = RideStatus.Paused)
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

    private fun tick() {
        val now = clock()
        val dt = now - lastTick
        lastTick = now
        var s = _state.value
        if (s.status != RideStatus.Running) return

        s = s.copy(segmentElapsedMs = s.segmentElapsedMs + dt, totalElapsedMs = s.totalElapsedMs + dt)

        val totalSec = s.totalElapsedMs / 1000
        if (totalSec != lastSampleSec) {
            lastSampleSec = totalSec
            val m = metrics()
            _samples.value += RideSample(
                posSec = (s.positionMs / 1000).toInt(),
                powerW = m.powerW,
                cadenceRpm = m.cadenceRpm,
                resistance = m.resistance,
                heartRate = m.heartRate,
            )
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
        val durationSec = (s.totalElapsedMs / 1000).toInt()
        val samples = _samples.value
        val record = RideRecord(
            id = UUID.randomUUID().toString(),
            startedAt = startedAt,
            programId = s.program?.id,
            summary = summarize(
                programName = s.program?.name ?: "Just ride",
                durationSec = durationSec,
                samples = samples,
                kcal = if (endKcal != null) endKcal - (startKcal ?: 0) else null,
            ),
        )
        _summary.value = record
        // HIST-1: save anything with at least a second ridden.
        if (durationSec >= 1) onFinished(record, RideTrack.of(s.program?.segments.orEmpty(), samples))
        cues.finished()
    }
}
