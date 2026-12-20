package io.ride.trainer.ui

import io.ride.trainer.ble.Link
import org.junit.Assert.assertEquals
import org.junit.Test

class DeviceStateTest {

    @Test // BIKE-15
    fun bikeStates() {
        assertEquals(DeviceState.Connected, deviceState(Link.Connected, remembered = true))
        assertEquals(DeviceState.Connecting, deviceState(Link.Connecting, remembered = true))
        assertEquals(DeviceState.Offline, deviceState(Link.Disconnected, remembered = true))
        assertEquals(DeviceState.Setup, deviceState(Link.Disconnected, remembered = false))
    }

    @Test // BIKE-15
    fun heartRateNeedsAFreshReadingToBeConnected() {
        assertEquals(DeviceState.Connected, deviceState(Link.Connected, remembered = true, hasReading = true))
        assertEquals(DeviceState.Waiting, deviceState(Link.Connected, remembered = true, hasReading = false))
        assertEquals(DeviceState.Connecting, deviceState(Link.Connecting, remembered = true, hasReading = false))
        assertEquals(DeviceState.Offline, deviceState(Link.Disconnected, remembered = true, hasReading = false))
        assertEquals(DeviceState.Setup, deviceState(Link.Disconnected, remembered = false, hasReading = false))
    }

    @Test // BIKE-15
    fun statusesAreOneWord() {
        DeviceState.entries.forEach { assertEquals(it.word, it.word.trim().split(' ').single()) }
    }
}
