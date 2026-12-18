package io.ride.trainer.ble

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Bluetooth payload parsing. See specs/02-bike.md. */
class ParsersTest {

    private fun bytes(vararg v: Int) = ByteArray(v.size) { v[it].toByte() }

    @Test // BIKE-9
    fun indoorBikeData_speedCadencePower() {
        // flags 0x0044: speed present (bit0=0), cadence (bit2), power (bit6)
        // speed 2500 -> 25.00 km/h, cadence 180 -> 90 rpm, power 150 W
        val d = Parsers.indoorBikeData(bytes(0x44, 0x00, 0xC4, 0x09, 0xB4, 0x00, 0x96, 0x00))!!
        assertEquals(25.0, d.speedKmh!!, 0.001)
        assertEquals(90.0, d.cadenceRpm!!, 0.001)
        assertEquals(150, d.powerW)
        assertNull(d.resistance)
    }

    @Test // BIKE-9
    fun indoorBikeData_moreDataFlagMeansNoSpeed() {
        // flags 0x0021: more data (no speed), resistance level 42
        val d = Parsers.indoorBikeData(bytes(0x21, 0x00, 0x2A, 0x00))!!
        assertNull(d.speedKmh)
        assertEquals(42, d.resistance)
    }

    @Test // BIKE-9
    fun indoorBikeData_energyAndHeartRate() {
        // flags 0x0305: more data (no speed), cadence, energy (total 35, per hour 400, per min 7), heart rate 140
        val d = Parsers.indoorBikeData(
            bytes(0x05, 0x03, 0xA0, 0x00, 0x23, 0x00, 0x90, 0x01, 0x07, 0x8C)
        )!!
        assertEquals(80.0, d.cadenceRpm!!, 0.001)
        assertEquals(35, d.totalKcal)
        assertEquals(140, d.heartRate)
    }

    @Test // BIKE-9
    fun indoorBikeData_truncatedPacketDoesNotCrash() {
        val d = Parsers.indoorBikeData(bytes(0x44, 0x00, 0xC4, 0x09, 0xB4))!!
        assertEquals(25.0, d.speedKmh!!, 0.001)
        assertNull(d.cadenceRpm)
    }

    @Test // BIKE-7
    fun cyclingPower_withCrank() {
        // flags 0x0020 (crank data), power 200, crank revs 10, time 1024
        val p = Parsers.cyclingPower(bytes(0x20, 0x00, 0xC8, 0x00, 0x0A, 0x00, 0x00, 0x04))!!
        assertEquals(200, p.powerW)
        assertEquals(10, p.crankRevs)
        assertEquals(1024, p.crankTime1024)
    }

    @Test // BIKE-7
    fun heartRate_8and16bit() {
        assertEquals(72, Parsers.heartRate(bytes(0x00, 72)))
        assertEquals(300, Parsers.heartRate(bytes(0x01, 0x2C, 0x01)))
    }

    @Test // BIKE-11
    fun crankCadence_handlesWraparound() {
        var t = 0L
        val c = CrankCadence { t }
        c.update(65535, 64512) // first sample only primes state
        t = 1000
        // 1 rev in 1024/1024 s across the 16-bit wrap -> 60 rpm
        assertEquals(60.0, c.update(0, 0), 0.001)
    }
}
