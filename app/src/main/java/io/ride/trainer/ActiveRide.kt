package io.ride.trainer

import android.media.AudioManager
import android.media.ToneGenerator
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.VibratorManager
import io.ride.trainer.ride.LiveMetrics
import io.ride.trainer.ride.RideSession
import io.ride.trainer.ride.RideStatus
import io.ride.trainer.ride.holdLinks
import io.ride.trainer.ride.holdWakeLock
import io.ride.trainer.ride.rideServiceOn
import io.ride.trainer.ride.isFresh
import io.ride.trainer.ride.mergeLive
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** RIDE-41: a safety net; no ride is this long. */
private const val WAKE_LOCK_TIMEOUT_MS = 6 * 60 * 60 * 1000L

/**
 * The live readings and the ride session, held by the app rather than the activity, so a ride carries on when
 * the activity goes, as it can when the picture-in-picture window is closed (RIDE-37).
 */
class ActiveRide(private val app: RideApp) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val bike = app.bike
    private val heartRate = app.heartRate

    /** Re-evaluate staleness once a second even if no new data arrives. */
    private val ticker = flow { while (true) { emit(SystemClock.elapsedRealtime()); delay(1000) } }

    val live: StateFlow<LiveMetrics> = combine(bike.metrics, heartRate.reading, ticker) { b, h, now -> mergeLive(b, h, now) }
        .stateIn(scope, SharingStarted.Eagerly, LiveMetrics())

    /** The sensor's own heart rate, or null if it has no fresh reading (HR-4). Shown on the home and Heart rate screens. */
    val sensorBpm: StateFlow<Int?> = combine(heartRate.reading, ticker) { h, now -> h.bpm.takeIf { isFresh(h.updatedAt, now) } }
        .stateIn(scope, SharingStarted.Eagerly, null)

    // Lazy, so a start of the app just for the reminder (PLAN-33) doesn't open an audio stream.
    private val tone by lazy { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 90) }
    private val vibrator = app.getSystemService(VibratorManager::class.java)?.defaultVibrator

    val session = RideSession(scope, { live.value }, object : RideSession.Cues {
        override fun countdown() { tone.startTone(ToneGenerator.TONE_PROP_BEEP, 120) }
        override fun segmentChange() {
            tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 400)
            vibrator?.vibrate(VibrationEffect.createOneShot(300, VibrationEffect.DEFAULT_AMPLITUDE))
        }
        override fun finished() { tone.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 800) }
        // RIDE-33: a soft two-note chime, unlike the countdown and segment beeps.
        override fun coachHint() { tone.startTone(ToneGenerator.TONE_PROP_ACK, 200) }
    }, onFinished = { record, track ->
        app.history.add(record, track)
        // PLAN-5: a ride from a plan day counts for it if long enough.
        record.plan?.let { p -> app.plans.onRideSaved(p.runId, p.date, record.id, record.summary.durationSec) }
        Reminders.clearIfDone(app) // PLAN-31
    }, maxHr = { app.settings.maxHr.value })

    /** RIDE-37: a ride is running or paused, or its summary is waiting to be seen, so the app opens on it. */
    val showing: Boolean
        get() = session.state.value.status.let { it == RideStatus.Running || it == RideStatus.Paused } ||
            session.summary.value != null

    /** BIKE-16: whether the activity is started (visible), as reported by MainActivity. */
    private var foreground = false

    /** RIDE-39: whether this ride's service has been started. It's started once, from the screen, as the ride starts. */
    private var serviceStarted = false

    /** RIDE-41. Not reference counted, so acquiring it again just renews it. */
    private val wakeLock = app.getSystemService(PowerManager::class.java)
        .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ride:ride").apply { setReferenceCounted(false) }

    init {
        scope.launch {
            session.state.map { it.status }.distinctUntilChanged().collect { status ->
                // BIKE-16: a ride ending in the background lets the links go then.
                applyLinkHold()
                applyService(status)
                applyWakeLock(status)
            }
        }
    }

    /** RIDE-39: the service runs while a ride is running or paused. */
    private fun applyService(status: RideStatus) {
        val on = rideServiceOn(status)
        if (on && !serviceStarted) RideService.start(app)
        if (!on && serviceStarted) RideService.stop(app)
        serviceStarted = on
    }

    /** RIDE-40: posts the notification again, e.g. once notifications have been allowed (PLAT-11). */
    fun refreshNotice() {
        if (serviceStarted) RideService.start(app)
    }

    /** RIDE-41: keep the CPU awake while running, with a long timeout in case a ride is never ended. */
    private fun applyWakeLock(status: RideStatus) {
        if (holdWakeLock(status)) wakeLock.acquire(WAKE_LOCK_TIMEOUT_MS)
        else if (wakeLock.isHeld) wakeLock.release()
    }

    /** BIKE-16: the app came to the foreground or went to the background (not counting rotation). */
    fun setForeground(value: Boolean) {
        foreground = value
        applyLinkHold()
    }

    private fun applyLinkHold() {
        if (holdLinks(foreground, session.state.value.status)) {
            bike.resume()
            heartRate.resume()
        } else {
            bike.release()
            heartRate.release()
        }
    }
}
