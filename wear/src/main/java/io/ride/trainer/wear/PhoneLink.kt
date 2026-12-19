package io.ride.trainer.wear

import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.google.android.gms.wearable.Node
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.tasks.await

/** Message paths shared with the phone app (keep in sync with app/watch/WatchLink.kt). */
object WatchProtocol {
    const val PATH_TELEMETRY = "/ride/telemetry"
    const val PATH_STATE = "/ride/state"
}

/** Sends telemetry to every connected phone running the Free Ride app. */
class PhoneLink(context: Context) {
    private val messages = Wearable.getMessageClient(context)
    private val nodeClient = Wearable.getNodeClient(context)
    private var nodes: List<Node> = emptyList()
    private var nodesAt = 0L

    /** True if at least one phone was reachable on the last send. */
    var connected = false
        private set

    suspend fun sendTelemetry(heartRate: Int?, totalKcal: Double?) {
        val payload = "${heartRate ?: ""},${totalKcal?.let { "%.1f".format(java.util.Locale.US, it) } ?: ""}"
        send(WatchProtocol.PATH_TELEMETRY, payload)
    }

    suspend fun sendState(running: Boolean) = send(WatchProtocol.PATH_STATE, if (running) "started" else "stopped")

    private suspend fun send(path: String, text: String) {
        try {
            val now = SystemClock.elapsedRealtime()
            if (nodes.isEmpty() || now - nodesAt > 30_000) {
                nodes = nodeClient.connectedNodes.await()
                nodesAt = now
            }
            val bytes = text.toByteArray(Charsets.UTF_8)
            nodes.forEach { messages.sendMessage(it.id, path, bytes).await() }
            connected = nodes.isNotEmpty()
        } catch (e: Exception) {
            Log.w("PhoneLink", "Send failed: ${e.message}")
            connected = false
            nodes = emptyList() // re-query next time
        }
    }
}
