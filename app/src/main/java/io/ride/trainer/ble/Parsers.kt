package io.ride.trainer.ble

import java.util.UUID

/** Standard Bluetooth SIG UUIDs used by bikes and heart-rate monitors. */
object Gatt {
    fun uuid16(x: Int): UUID = UUID.fromString("0000%04x-0000-1000-8000-00805f9b34fb".format(x))

    val FTMS: UUID = uuid16(0x1826)
    val INDOOR_BIKE_DATA: UUID = uuid16(0x2AD2)
    val CPS: UUID = uuid16(0x1818)
    val CP_MEASUREMENT: UUID = uuid16(0x2A63)
    val CSC: UUID = uuid16(0x1816)
    val CSC_MEASUREMENT: UUID = uuid16(0x2A5B)
    val HRS: UUID = uuid16(0x180D)
    val HR_MEASUREMENT: UUID = uuid16(0x2A37)
    val CCCD: UUID = uuid16(0x2902)

    private val names = mapOf(
        FTMS to "Fitness Machine (FTMS)",
        CPS to "Cycling Power",
        CSC to "Speed & Cadence",
        HRS to "Heart Rate",
        uuid16(0x180A) to "Device Info",
        uuid16(0x180F) to "Battery",
        uuid16(0x1800) to "Generic Access",
        uuid16(0x1801) to "Generic Attribute",
    )

    fun describe(uuid: UUID): String {
        names[uuid]?.let { return it }
        val s = uuid.toString()
        return if (s.endsWith("-0000-1000-8000-00805f9b34fb")) "0x" + s.substring(4, 8).uppercase() else s
    }
}

private class Reader(private val b: ByteArray) {
    var i = 0
    fun has(n: Int) = i + n <= b.size
    fun u8(): Int = (b[i++].toInt() and 0xFF)
    fun u16(): Int = u8() or (u8() shl 8)
    fun s16(): Int = u16().toShort().toInt()
    fun u24(): Int = u16() or (u8() shl 16)
    fun skip(n: Int) { i += n }
}

/** Fields from an FTMS Indoor Bike Data notification. Absent fields are null. */
data class IndoorBikeData(
    val speedKmh: Double? = null,
    val cadenceRpm: Double? = null,
    val distanceM: Int? = null,
    val resistance: Int? = null,
    val powerW: Int? = null,
    val totalKcal: Int? = null,
    val heartRate: Int? = null,
    val elapsedSec: Int? = null,
)

object Parsers {

    /**
     * FTMS Indoor Bike Data (0x2AD2). Note bit 0 is inverted: when it is 0, speed IS present.
     * Bikes may split fields across several notifications; callers merge non-null fields.
     */
    fun indoorBikeData(bytes: ByteArray): IndoorBikeData? {
        val r = Reader(bytes)
        if (!r.has(2)) return null
        val f = r.u16()
        fun bit(n: Int) = (f shr n) and 1 == 1
        var out = IndoorBikeData()
        try {
            if (!bit(0) && r.has(2)) out = out.copy(speedKmh = r.u16() / 100.0)
            if (bit(1)) r.skip(2) // average speed
            if (bit(2) && r.has(2)) out = out.copy(cadenceRpm = r.u16() / 2.0)
            if (bit(3)) r.skip(2) // average cadence
            if (bit(4) && r.has(3)) out = out.copy(distanceM = r.u24())
            if (bit(5) && r.has(2)) out = out.copy(resistance = r.s16())
            if (bit(6) && r.has(2)) out = out.copy(powerW = r.s16())
            if (bit(7)) r.skip(2) // average power
            if (bit(8) && r.has(5)) {
                val total = r.u16()
                r.skip(3) // per hour, per minute
                if (total != 0xFFFF) out = out.copy(totalKcal = total)
            }
            if (bit(9) && r.has(1)) out = out.copy(heartRate = r.u8().takeIf { it > 0 })
            if (bit(10)) r.skip(1) // metabolic equivalent
            if (bit(11) && r.has(2)) out = out.copy(elapsedSec = r.u16())
        } catch (_: IndexOutOfBoundsException) {
            // Truncated packet: keep whatever parsed cleanly.
        }
        return out
    }

    data class CyclingPower(val powerW: Int, val crankRevs: Int?, val crankTime1024: Int?)

    /** Cycling Power Measurement (0x2A63). */
    fun cyclingPower(bytes: ByteArray): CyclingPower? {
        val r = Reader(bytes)
        if (!r.has(4)) return null
        val f = r.u16()
        val power = r.s16()
        if (f and 0x01 != 0) r.skip(1) // pedal power balance
        if (f and 0x04 != 0) r.skip(2) // accumulated torque
        if (f and 0x10 != 0) r.skip(6) // wheel revolutions
        if (f and 0x20 != 0 && r.has(4)) return CyclingPower(power, r.u16(), r.u16())
        return CyclingPower(power, null, null)
    }

    data class Crank(val revs: Int, val time1024: Int)

    /** CSC Measurement (0x2A5B). Returns crank data if present. */
    fun cscCrank(bytes: ByteArray): Crank? {
        val r = Reader(bytes)
        if (!r.has(1)) return null
        val f = r.u8()
        if (f and 0x01 != 0) r.skip(6)
        if (f and 0x02 != 0 && r.has(4)) return Crank(r.u16(), r.u16())
        return null
    }

    /** Heart Rate Measurement (0x2A37). */
    fun heartRate(bytes: ByteArray): Int? {
        val r = Reader(bytes)
        if (!r.has(2)) return null
        val f = r.u8()
        return if (f and 0x01 != 0) { if (r.has(2)) r.u16() else null } else r.u8()
    }
}

/** Turns cumulative crank revolutions + event times (1/1024 s, both wrapping at 16 bits) into rpm. */
class CrankCadence(private val now: () -> Long) {
    private var lastRevs = -1
    private var lastTime = 0
    private var lastChange = 0L
    private var rpm = 0.0

    fun update(revs: Int, time1024: Int): Double {
        val t = now()
        if (lastRevs >= 0) {
            val dRevs = (revs - lastRevs) and 0xFFFF
            val dTime = (time1024 - lastTime) and 0xFFFF
            if (dRevs > 0 && dTime > 0) {
                rpm = dRevs * 60.0 * 1024.0 / dTime
                lastChange = t
            } else if (t - lastChange > 3000) {
                rpm = 0.0 // no new crank events for 3 s: rider stopped
            }
        } else {
            lastChange = t
        }
        lastRevs = revs
        lastTime = time1024
        return rpm
    }

    fun reset() { lastRevs = -1; rpm = 0.0 }
}

fun ByteArray.toHex(): String = joinToString(" ") { "%02X".format(it) }
