package io.ride.trainer.ble

import android.bluetooth.BluetoothGatt
import android.content.Context
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

data class BikeMetrics(
    val powerW: Int? = null,
    val cadenceRpm: Double? = null,
    val resistance: Int? = null,
    val speedKmh: Double? = null,
    val heartRate: Int? = null,
    val totalKcal: Int? = null,
    val updatedAt: Long = 0L,
)

/** BIKE-2: devices advertising a cycling service, or with a bike-like name, are listed first. */
fun looksLikeBike(d: FoundDevice): Boolean =
    d.services.any { it == Gatt.FTMS || it == Gatt.CPS || it == Gatt.CSC } ||
        (d.name ?: "").contains(Regex("bowflex|c6|ic bike|ic4|schwinn|nautilus", RegexOption.IGNORE_CASE))

/**
 * Connects to the bike over BLE and turns notifications into [BikeMetrics].
 * Prefers FTMS, then Cycling Power, then Speed & Cadence (BIKE-7). Also reads a heart-rate
 * service if the bike relays one (e.g. from the C6 armband).
 */
class BikeConnection(context: Context) : BleLink(context, "bike") {

    private val _metrics = MutableStateFlow(BikeMetrics())
    val metrics: StateFlow<BikeMetrics> = _metrics.asStateFlow()

    private val crank = CrankCadence { SystemClock.elapsedRealtime() }

    override fun isLikely(d: FoundDevice) = looksLikeBike(d)

    override fun chooseSubscriptions(g: BluetoothGatt): Subscriptions {
        val ftms = g.getService(Gatt.FTMS)?.getCharacteristic(Gatt.INDOOR_BIKE_DATA)
        val cps = g.getService(Gatt.CPS)?.getCharacteristic(Gatt.CP_MEASUREMENT)
        val csc = g.getService(Gatt.CSC)?.getCharacteristic(Gatt.CSC_MEASUREMENT)
        val hr = g.getService(Gatt.HRS)?.getCharacteristic(Gatt.HR_MEASUREMENT)
        val primary = ftms ?: cps ?: csc
        val source = when (primary) {
            ftms -> "FTMS"
            cps -> "Cycling Power"
            csc -> "Speed & Cadence"
            else -> null
        }
        return Subscriptions(
            characteristics = listOfNotNull(primary, hr),
            source = source,
            error = if (primary == null) "No cycling data service found" else null,
        )
    }

    override fun onReset() {
        _metrics.value = BikeMetrics()
        crank.reset()
    }

    override fun onData(uuid: UUID, value: ByteArray, now: Long) {
        when (uuid) {
            Gatt.INDOOR_BIKE_DATA -> Parsers.indoorBikeData(value)?.let { d ->
                _metrics.update {
                    it.copy(
                        powerW = d.powerW ?: it.powerW,
                        cadenceRpm = d.cadenceRpm ?: it.cadenceRpm,
                        resistance = d.resistance ?: it.resistance,
                        speedKmh = d.speedKmh ?: it.speedKmh,
                        heartRate = d.heartRate ?: it.heartRate,
                        totalKcal = d.totalKcal ?: it.totalKcal,
                        updatedAt = now,
                    )
                }
            }
            Gatt.CP_MEASUREMENT -> Parsers.cyclingPower(value)?.let { p ->
                val cadence = if (p.crankRevs != null && p.crankTime1024 != null) crank.update(p.crankRevs, p.crankTime1024) else null
                _metrics.update { it.copy(powerW = p.powerW, cadenceRpm = cadence ?: it.cadenceRpm, updatedAt = now) }
            }
            Gatt.CSC_MEASUREMENT -> Parsers.cscCrank(value)?.let { c ->
                val cadence = crank.update(c.revs, c.time1024)
                _metrics.update { it.copy(cadenceRpm = cadence, updatedAt = now) }
            }
            Gatt.HR_MEASUREMENT -> Parsers.heartRate(value)?.let { bpm ->
                _metrics.update { it.copy(heartRate = bpm.takeIf { b -> b > 0 }, updatedAt = now) }
            }
        }
    }
}
