package io.ride.trainer

import android.app.Application
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.VibratorManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.ride.trainer.data.Plan
import io.ride.trainer.data.Workout
import io.ride.trainer.data.heldMaxHeartRate
import io.ride.trainer.ride.PlanRef
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.LocalDate
import java.time.ZoneId
import io.ride.trainer.ride.LiveMetrics
import io.ride.trainer.ride.RideSession
import io.ride.trainer.ride.holdLinks
import io.ride.trainer.ride.isFresh
import io.ride.trainer.ride.mergeLive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val ride = app as RideApp
    val workouts = ride.workouts
    val history = ride.history
    val settings = ride.settings
    val plans = ride.plans

    /** Today in the phone's time zone, for plan days (PLAN-5). */
    fun today(): LocalDate = LocalDate.now(ZoneId.systemDefault())

    /** A plan being made or edited, shared by the generator, plan editor and workout editor (PLAN-13, PLAN-14). */
    val planDraft = MutableStateFlow<Plan?>(null)
    /** The plan as it was when editing began, or null for a new one (PLAN-13). */
    var planDraftOriginal: Plan? = null

    /** PLAN-13: starts editing [plan] (null: a new plan with one empty week). */
    fun editPlan(plan: Plan?) {
        planDraftOriginal = plan
        planDraft.value = plan ?: Plan()
    }

    /**
     * PLAN-23: the workout being previewed, and the active plan day it's scheduled for, if any ([key]: PLAN-28).
     * [oneOff]: a saved workout opened from Home, ridable as a one-off (HOME-5).
     */
    data class Preview(val workout: Workout, val runId: String? = null, val key: String? = null, val oneOff: Boolean = false)
    val preview = MutableStateFlow<Preview?>(null)

    /** HIST-16: List or Month, remembered while the app runs. Month first. */
    var historyMonth by mutableStateOf(true)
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
        // RIDE-33: a soft two-note chime, unlike the countdown and segment beeps.
        override fun coachHint() { tone.startTone(ToneGenerator.TONE_PROP_ACK, 200) }
    }, onFinished = { record, track ->
        history.add(record, track)
        // PLAN-5: a ride from a plan day counts for it if long enough.
        record.plan?.let { p -> plans.onRideSaved(p.runId, p.date, record.id, record.summary.durationSec) }
        Reminders.clearIfDone(ride) // PLAN-31
    }, maxHr = { settings.maxHr.value })

    /** BIKE-16: whether the activity is started (visible), as reported by MainActivity. */
    private var foreground = true

    init {
        // BIKE-16: a ride ending in the background lets the links go then.
        viewModelScope.launch { session.state.map { it.status }.distinctUntilChanged().collect { applyLinkHold() } }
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

    /** HIST-2, HIST-9; PLAN-5: a deleted ride stops counting for its plan day. */
    fun deleteRide(id: String) {
        history.delete(id)
        plans.onRideDeleted(id)
    }

    /** PLAN-30: turns the morning reminder on or off. */
    fun setReminderOn(on: Boolean) {
        settings.setReminderOn(on)
        Reminders.schedule(ride)
    }

    /** PLAN-30: sets the reminder time, in minutes after midnight. */
    fun setReminderMinutes(minutes: Int) {
        settings.setReminderMinutes(minutes)
        Reminders.schedule(ride)
    }

    /**
     * PLAN-32: a tapped reminder, for the navigation to act on once. [key] is the plan day (PLAN-28) when the
     * reminder was for one workout.
     */
    data class ReminderTap(val runId: String, val key: String?)
    val reminderTap = MutableStateFlow<ReminderTap?>(null)

    /**
     * PLAN-32: what a tapped reminder opens: the day's preview, set in [preview], if it's still today's and not
     * done in the active plan; otherwise Home (false).
     */
    fun openReminder(tap: ReminderTap): Boolean {
        val today = today()
        val run = plans.active(today)?.takeIf { it.id == tap.runId } ?: return false
        val day = tap.key?.let(run::day)?.takeIf { !it.done && it.localDate == today } ?: return false
        preview.value = Preview(day.workout, run.id, day.key)
        return true
    }

    /** RIDE-20: rides the scheduled plan day [key] (PLAN-28). */
    fun startPlanDay(runId: String, key: String) {
        val run = plans.run(runId) ?: return
        val day = run.day(key) ?: return
        session.start(day.workout, PlanRef(run.planId, run.id, day.key))
    }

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
