package io.ride.trainer.ride

import io.ride.trainer.ble.BikeMetrics
import io.ride.trainer.ble.HeartRateReading
import kotlin.math.roundToInt

/** Readings older than this are stale and not shown (BIKE-12, HR-4). */
const val STALE_MS = 5_000L

fun isFresh(updatedAt: Long, now: Long) = updatedAt > 0 && now - updatedAt < STALE_MS

/** Combines the bike's and the heart-rate sensor's latest readings into what the rider sees at [now]. */
fun mergeLive(bike: BikeMetrics, sensor: HeartRateReading, now: Long): LiveMetrics {
    val bikeFresh = isFresh(bike.updatedAt, now)
    val sensorHr = sensor.bpm.takeIf { isFresh(sensor.updatedAt, now) }
    val bikeHr = bike.heartRate.takeIf { bikeFresh }
    return LiveMetrics(
        powerW = bike.powerW.takeIf { bikeFresh },
        cadenceRpm = bike.cadenceRpm?.roundToInt().takeIf { bikeFresh },
        resistance = bike.resistance.takeIf { bikeFresh },
        // HR-5: prefer the sensor the rider chose; fall back to the bike's armband.
        heartRate = sensorHr ?: bikeHr,
        heartRateSource = when {
            sensorHr != null -> "Sensor"
            bikeHr != null -> "Bike"
            else -> null
        },
        kcal = bike.totalKcal, // RIDE-13
    )
}
