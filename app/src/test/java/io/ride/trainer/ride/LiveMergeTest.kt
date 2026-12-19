package io.ride.trainer.ride

import io.ride.trainer.ble.BikeMetrics
import io.ride.trainer.ble.HeartRateReading
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Combining bike and heart-rate sensor readings. See specs/03-heart-rate.md. */
class LiveMergeTest {

    private val now = 100_000L

    @Test // HR-5
    fun freshSensorTakesPriorityOverBike() {
        val m = mergeLive(BikeMetrics(heartRate = 120, updatedAt = now - 1000), HeartRateReading(140, now - 1000), now)
        assertEquals(140, m.heartRate)
        assertEquals("Sensor", m.heartRateSource)
    }

    @Test // HR-5
    fun fallsBackToBikeWithoutSensor() {
        val m = mergeLive(BikeMetrics(heartRate = 120, updatedAt = now - 1000), HeartRateReading(), now)
        assertEquals(120, m.heartRate)
        assertEquals("Bike", m.heartRateSource)
    }

    @Test // HR-4
    fun staleSensorIsNotShown() {
        val m = mergeLive(BikeMetrics(), HeartRateReading(140, now - STALE_MS), now)
        assertNull(m.heartRate)
        assertNull(m.heartRateSource)
    }

    @Test // HR-4, HR-5
    fun staleSensorFallsBackToFreshBike() {
        val m = mergeLive(BikeMetrics(heartRate = 120, updatedAt = now - 1000), HeartRateReading(140, now - 6000), now)
        assertEquals(120, m.heartRate)
        assertEquals("Bike", m.heartRateSource)
    }

    @Test // BIKE-12
    fun staleBikeValuesAreNotShown() {
        val m = mergeLive(BikeMetrics(powerW = 150, cadenceRpm = 89.6, resistance = 30, updatedAt = now - 6000), HeartRateReading(), now)
        assertNull(m.powerW)
        assertNull(m.cadenceRpm)
        assertNull(m.resistance)
    }

    @Test // BIKE-12
    fun freshBikeValuesAreShown() {
        val m = mergeLive(BikeMetrics(powerW = 150, cadenceRpm = 89.6, resistance = 30, updatedAt = now - 1000), HeartRateReading(), now)
        assertEquals(150, m.powerW)
        assertEquals(90, m.cadenceRpm)
        assertEquals(30, m.resistance)
    }

    @Test // RIDE-13
    fun caloriesComeFromTheBike() {
        val m = mergeLive(BikeMetrics(totalKcal = 42, updatedAt = now - 1000), HeartRateReading(140, now - 1000), now)
        assertEquals(42, m.kcal)
    }
}
