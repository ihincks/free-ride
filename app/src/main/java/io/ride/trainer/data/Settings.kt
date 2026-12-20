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

    private companion object {
        const val KEY_MAX_HR = "max_hr"
    }
}
