package io.ride.trainer.watch

import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.google.android.gms.wearable.MessageClient
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Message paths shared with the watch app (keep in sync with wear/PhoneLink.kt). */
object WatchProtocol {
    /** Payload: UTF-8 "heartRate,totalKcal", either field may be empty. */
    const val PATH_TELEMETRY = "/ride/telemetry"
    /** Payload: UTF-8 "started" or "stopped". */
    const val PATH_STATE = "/ride/state"
}

data class WatchData(
    val heartRate: Int? = null,
    val totalKcal: Double? = null,
    val exerciseRunning: Boolean = false,
    /** elapsedRealtime of the last message; 0 if never heard from the watch. */
    val receivedAt: Long = 0L,
)

/** Receives live heart rate from the paired Wear OS watch over the Wearable Data Layer (WATCH-5). */
class WatchLink(context: Context) : MessageClient.OnMessageReceivedListener {

    private val client = Wearable.getMessageClient(context)
    private val _data = MutableStateFlow(WatchData())
    val data: StateFlow<WatchData> = _data.asStateFlow()

    fun start() {
        client.addListener(this)
    }

    fun stop() {
        client.removeListener(this)
    }

    override fun onMessageReceived(event: MessageEvent) {
        val text = String(event.data, Charsets.UTF_8)
        val now = SystemClock.elapsedRealtime()
        when (event.path) {
            WatchProtocol.PATH_TELEMETRY -> {
                val parts = text.split(",")
                _data.value = _data.value.copy(
                    heartRate = parts.getOrNull(0)?.toIntOrNull()?.takeIf { it > 0 },
                    totalKcal = parts.getOrNull(1)?.toDoubleOrNull(),
                    exerciseRunning = true,
                    receivedAt = now,
                )
            }
            WatchProtocol.PATH_STATE -> {
                val running = text == "started"
                _data.value = _data.value.copy(
                    exerciseRunning = running,
                    heartRate = if (running) _data.value.heartRate else null,
                    receivedAt = now,
                )
            }
            else -> Log.d("WatchLink", "Ignoring ${event.path}")
        }
    }
}
