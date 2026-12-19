package io.ride.trainer.ble

import android.bluetooth.BluetoothGatt
import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

data class HeartRateReading(
    val bpm: Int? = null,
    /** elapsedRealtime of the last reading; 0 if none yet. */
    val updatedAt: Long = 0L,
)

/** HR-1: devices advertising the Heart Rate service are listed first. */
fun looksLikeHeartRateSensor(d: FoundDevice): Boolean = Gatt.HRS in d.services

/**
 * A standard Bluetooth heart-rate sensor (03-heart-rate.md): a chest strap, or a watch sharing
 * its heart rate, such as a Pixel Watch with "Share heart rate" on.
 */
class HeartRateSensor(context: Context) : BleLink(context, "hr") {

    private val _reading = MutableStateFlow(HeartRateReading())
    val reading: StateFlow<HeartRateReading> = _reading.asStateFlow()

    override fun isLikely(d: FoundDevice) = looksLikeHeartRateSensor(d)

    override fun chooseSubscriptions(g: BluetoothGatt): Subscriptions {
        val hr = g.getService(Gatt.HRS)?.getCharacteristic(Gatt.HR_MEASUREMENT)
        return Subscriptions(
            characteristics = listOfNotNull(hr),
            source = if (hr != null) "Heart Rate" else null,
            error = if (hr == null) "No heart-rate service found" else null, // HR-3
        )
    }

    override fun onReset() {
        _reading.value = HeartRateReading()
    }

    override fun onData(uuid: UUID, value: ByteArray, now: Long) {
        if (uuid != Gatt.HR_MEASUREMENT) return
        Parsers.heartRate(value)?.let { bpm ->
            _reading.value = HeartRateReading(bpm = bpm.takeIf { it > 0 }, updatedAt = now)
        }
    }
}
