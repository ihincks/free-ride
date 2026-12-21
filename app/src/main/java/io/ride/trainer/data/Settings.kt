package io.ride.trainer.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The rider's own settings, kept in shared preferences. */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _maxHr = MutableStateFlow(prefs.getInt(KEY_MAX_HR, 0).takeIf { Zones.isValidMaxHr(it) })
    /** HR-8: max heart rate in bpm, or null if not set. */
    val maxHr: StateFlow<Int?> = _maxHr.asStateFlow()

    /** HR-8, HR-11. Values outside 100–230 are ignored; null clears it. */
    fun setMaxHr(bpm: Int?) {
        if (bpm != null && !Zones.isValidMaxHr(bpm)) return
        prefs.edit().apply { if (bpm == null) remove(KEY_MAX_HR) else putInt(KEY_MAX_HR, bpm) }.apply()
        _maxHr.value = bpm
    }

    private val _reminderOn = MutableStateFlow(prefs.getBoolean(KEY_REMINDER_ON, false))
    /** PLAN-30: the morning reminder's switch, off at first. */
    val reminderOn: StateFlow<Boolean> = _reminderOn.asStateFlow()

    private val _reminderMinutes = MutableStateFlow(
        prefs.getInt(KEY_REMINDER_MINUTES, DEFAULT_REMINDER_MINUTES).takeIf { it in 0 until 24 * 60 } ?: DEFAULT_REMINDER_MINUTES
    )
    /** PLAN-30: the reminder time, in minutes after midnight; 7:00 at first. */
    val reminderMinutes: StateFlow<Int> = _reminderMinutes.asStateFlow()

    fun setReminderOn(on: Boolean) {
        prefs.edit().putBoolean(KEY_REMINDER_ON, on).apply()
        _reminderOn.value = on
    }

    fun setReminderMinutes(minutes: Int) {
        if (minutes !in 0 until 24 * 60) return
        prefs.edit().putInt(KEY_REMINDER_MINUTES, minutes).apply()
        _reminderMinutes.value = minutes
    }

    private companion object {
        const val KEY_MAX_HR = "max_hr"
        const val KEY_REMINDER_ON = "reminder_on"
        const val KEY_REMINDER_MINUTES = "reminder_minutes"
    }
}
