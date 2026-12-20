package io.ride.trainer

import android.app.Application
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.VibratorManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.ride.trainer.data.heldMaxHeartRate
import io.ride.trainer.ride.LiveMetrics
import io.ride.trainer.ride.RideSession
import io.ride.trainer.ride.isFresh
import io.ride.trainer.ride.mergeLive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val ride = app as RideApp
    val workouts = ride.workouts
    val history = ride.history
    val settings = ride.settings
    val bike = ride.bike
    val heartRate = ride.heartRate

    /** Re-evaluate staleness once a second even if no new data arrives. */
    private val ticker = flow { while (true) { emit(SystemClock.elapsedRealtime()); delay(1000) } }

    val live: StateFlow<LiveMetrics> = combine(bike.metrics, heartRate.reading, ticker) { b, h, now -> mergeLive(b, h, now) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, LiveMetrics())

    /** The sensor's own heart rate, or null if it has no fresh reading (HR-4). Shown on the home and Heart rate screens. */
    val sensorBpm: StateFlow<Int?> = combine(heartRate.reading, ticker) { h, now -> h.bpm.takeIf { isFresh(h.updatedAt, now) } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 90)
    private val vibrator = app.getSystemService(VibratorManager::class.java)?.defaultVibrator

    val session = RideSession(viewModelScope, { live.value }, object : RideSession.Cues {
        override fun countdown() { tone.startTone(ToneGenerator.TONE_PROP_BEEP, 120) }
        override fun segmentChange() {
            tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 400)
            vibrator?.vibrate(VibrationEffect.createOneShot(300, VibrationEffect.DEFAULT_AMPLITUDE))
        }
        override fun finished() { tone.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 800) }
    }, onFinished = { record, track -> history.add(record, track) }, maxHr = { settings.maxHr.value })

    /** HR-10: the highest heart rate held for 10 s in any saved ride, or null if none has heart rate. */
    suspend fun suggestedMaxHr(): Int? = withContext(Dispatchers.IO) {
        history.rides.value.mapNotNull { r ->
            // The index's max heart rate is an upper bound, so rides without heart rate aren't opened.
            if (r.summary.maxHeartRate == null) null else history.track(r.id)?.let { heldMaxHeartRate(it.heartRate) }
        }.maxOrNull()
    }

    override fun onCleared() {
        tone.release()
    }
}
