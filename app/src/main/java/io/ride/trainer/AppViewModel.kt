package io.ride.trainer

import android.app.Application
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.VibratorManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.ride.trainer.ble.BikeMetrics
import io.ride.trainer.ride.LiveMetrics
import io.ride.trainer.ride.RideSession
import io.ride.trainer.watch.WatchData
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlin.math.roundToInt

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val ride = app as RideApp
    val programs = ride.programs
    val history = ride.history
    val bike = ride.bike
    val watch = ride.watch

    /** Re-evaluate staleness once a second even if no new data arrives. */
    private val ticker = flow { while (true) { emit(SystemClock.elapsedRealtime()); delay(1000) } }

    val live: StateFlow<LiveMetrics> = combine(bike.metrics, watch.data, ticker) { b, w, now -> merge(b, w, now) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, LiveMetrics())

    val watchFresh: StateFlow<Boolean> = combine(watch.data, ticker) { w, now -> isFresh(w, now) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 90)
    private val vibrator = app.getSystemService(VibratorManager::class.java)?.defaultVibrator

    val session = RideSession(viewModelScope, { live.value }, object : RideSession.Cues {
        override fun countdown() { tone.startTone(ToneGenerator.TONE_PROP_BEEP, 120) }
        override fun segmentChange() {
            tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 400)
            vibrator?.vibrate(VibrationEffect.createOneShot(300, VibrationEffect.DEFAULT_AMPLITUDE))
        }
        override fun finished() { tone.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 800) }
    }, onFinished = { record, track -> history.add(record, track) })

    override fun onCleared() {
        tone.release()
    }

    private fun isFresh(w: WatchData, now: Long) = w.receivedAt > 0 && now - w.receivedAt < STALE_MS && w.exerciseRunning

    private fun merge(b: BikeMetrics, w: WatchData, now: Long): LiveMetrics {
        val bikeFresh = b.updatedAt > 0 && now - b.updatedAt < STALE_MS
        val watchHr = w.heartRate.takeIf { isFresh(w, now) }
        val bikeHr = b.heartRate.takeIf { bikeFresh }
        return LiveMetrics(
            powerW = b.powerW.takeIf { bikeFresh },
            cadenceRpm = b.cadenceRpm?.roundToInt().takeIf { bikeFresh },
            resistance = b.resistance.takeIf { bikeFresh },
            // Prefer the watch: it's what the user chose. Fall back to the bike's armband.
            heartRate = watchHr ?: bikeHr,
            heartRateSource = when {
                watchHr != null -> "Watch"
                bikeHr != null -> "Bike"
                else -> null
            },
            kcal = w.totalKcal?.roundToInt()?.takeIf { isFresh(w, now) } ?: b.totalKcal,
        )
    }

    companion object {
        private const val STALE_MS = 5_000L
    }
}
