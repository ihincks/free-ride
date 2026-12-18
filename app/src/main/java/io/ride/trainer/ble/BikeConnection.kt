package io.ride.trainer.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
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

data class FoundDevice(
    val address: String,
    val name: String?,
    val rssi: Int,
    val services: List<UUID>,
) {
    val looksLikeBike: Boolean
        get() = services.any { it == Gatt.FTMS || it == Gatt.CPS || it == Gatt.CSC } ||
            (name ?: "").contains(Regex("bowflex|c6|ic bike|ic4|schwinn|nautilus", RegexOption.IGNORE_CASE))
}

enum class Link { Disconnected, Connecting, Connected }

data class BikeStatus(
    val link: Link = Link.Disconnected,
    val name: String? = null,
    val address: String? = null,
    /** Service names found on the bike, for the diagnostics screen. */
    val services: List<String> = emptyList(),
    /** Which data source we subscribed to: FTMS, Cycling Power or CSC. */
    val source: String? = null,
    /** Last raw packet per characteristic, hex. Lets us see what the C6 actually sends. */
    val raw: Map<String, String> = emptyMap(),
    val error: String? = null,
)

/**
 * Connects to the bike over BLE and turns notifications into [BikeMetrics].
 * Prefers FTMS, then Cycling Power, then Speed & Cadence. Also reads a heart-rate
 * service if the bike relays one (e.g. from the C6 armband).
 */
@SuppressLint("MissingPermission") // Permissions are requested in MainActivity before use.
class BikeConnection(private val context: Context) {

    private val adapter get() = context.getSystemService(BluetoothManager::class.java)?.adapter
    private val prefs = context.getSharedPreferences("bike", Context.MODE_PRIVATE)
    private val main = Handler(Looper.getMainLooper())

    private val _scanResults = MutableStateFlow<List<FoundDevice>>(emptyList())
    val scanResults: StateFlow<List<FoundDevice>> = _scanResults.asStateFlow()
    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()
    private val _status = MutableStateFlow(BikeStatus())
    val status: StateFlow<BikeStatus> = _status.asStateFlow()
    private val _metrics = MutableStateFlow(BikeMetrics())
    val metrics: StateFlow<BikeMetrics> = _metrics.asStateFlow()

    val savedAddress: String? get() = prefs.getString(KEY_ADDRESS, null)
    val savedName: String? get() = prefs.getString(KEY_NAME, null)

    private var gatt: BluetoothGatt? = null
    private var wantConnected = false
    private val pending = ArrayDeque<BluetoothGattCharacteristic>()
    private val crank = CrankCadence { SystemClock.elapsedRealtime() }

    // ---- Scanning ----

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val d = FoundDevice(
                address = result.device.address,
                name = result.scanRecord?.deviceName ?: result.device.name,
                rssi = result.rssi,
                services = result.scanRecord?.serviceUuids?.map { it.uuid } ?: emptyList(),
            )
            _scanResults.update { list ->
                (list.filterNot { it.address == d.address } + d)
                    .sortedWith(compareByDescending<FoundDevice> { it.looksLikeBike }.thenByDescending { it.rssi })
            }
        }

        override fun onScanFailed(errorCode: Int) {
            _scanning.value = false
            _status.update { it.copy(error = "Scan failed (code $errorCode)") }
        }
    }

    fun startScan() {
        val scanner = adapter?.takeIf { it.isEnabled }?.bluetoothLeScanner
        if (scanner == null) {
            _status.update { it.copy(error = "Bluetooth is off") }
            return
        }
        _scanResults.value = emptyList()
        // No service filter: the C6 may not advertise its services, so show everything named.
        scanner.startScan(null, ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), scanCallback)
        _scanning.value = true
        main.postDelayed({ stopScan() }, 20_000)
    }

    fun stopScan() {
        if (!_scanning.value) return
        adapter?.bluetoothLeScanner?.stopScan(scanCallback)
        _scanning.value = false
    }

    // ---- Connection ----

    fun connect(address: String, name: String? = null) {
        stopScan()
        closeGatt()
        val device: BluetoothDevice = adapter?.getRemoteDevice(address) ?: return
        wantConnected = true
        prefs.edit().putString(KEY_ADDRESS, address).putString(KEY_NAME, name ?: savedName).apply()
        _status.value = BikeStatus(link = Link.Connecting, name = name ?: savedName, address = address)
        gatt = device.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE)
    }

    fun connectSaved() {
        if (_status.value.link != Link.Disconnected) return
        savedAddress?.let { connect(it, savedName) }
    }

    fun disconnect() {
        wantConnected = false
        main.removeCallbacksAndMessages(null)
        closeGatt()
        _status.update { BikeStatus(name = it.name, address = it.address) }
        _metrics.value = BikeMetrics()
    }

    fun forget() {
        disconnect()
        prefs.edit().clear().apply()
    }

    private fun closeGatt() {
        gatt?.let {
            it.disconnect()
            it.close()
        }
        gatt = null
        pending.clear()
        crank.reset()
    }

    private val callback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            if (g != gatt) return
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    _status.update { it.copy(link = Link.Connecting, error = null) }
                    g.discoverServices()
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    g.close()
                    gatt = null
                    _metrics.value = BikeMetrics()
                    _status.update {
                        it.copy(link = Link.Disconnected, error = if (status != 0) "Disconnected (status $status)" else null)
                    }
                    if (wantConnected) {
                        // Bike turned off or went out of range: keep trying quietly.
                        val address = g.device.address
                        main.postDelayed({ if (wantConnected) connect(address) }, RECONNECT_MS)
                    }
                }
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            if (g != gatt) return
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
            _status.update {
                it.copy(
                    link = Link.Connected,
                    services = g.services.map { s -> Gatt.describe(s.uuid) },
                    source = source,
                    error = if (primary == null) "No cycling data service found" else null,
                )
            }
            pending.clear()
            listOfNotNull(primary, hr).forEach { pending.addLast(it) }
            subscribeNext(g)
        }

        override fun onDescriptorWrite(g: BluetoothGatt, d: BluetoothGattDescriptor, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                Log.w(TAG, "Subscribe to ${d.characteristic.uuid} failed: $status")
            }
            subscribeNext(g)
        }

        override fun onCharacteristicChanged(g: BluetoothGatt, ch: BluetoothGattCharacteristic, value: ByteArray) {
            handle(ch.uuid, value)
        }
    }

    /** Android allows one GATT operation at a time, so subscriptions go through a queue. */
    private fun subscribeNext(g: BluetoothGatt) {
        val ch = pending.removeFirstOrNull() ?: return
        g.setCharacteristicNotification(ch, true)
        val cccd = ch.getDescriptor(Gatt.CCCD)
        if (cccd == null) {
            subscribeNext(g)
            return
        }
        val canNotify = ch.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY != 0
        val value = if (canNotify) BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
        else BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
        g.writeDescriptor(cccd, value)
    }

    private fun handle(uuid: UUID, value: ByteArray) {
        val now = SystemClock.elapsedRealtime()
        _status.update { it.copy(raw = it.raw + (Gatt.describe(uuid) to value.toHex())) }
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

    companion object {
        private const val TAG = "BikeConnection"
        private const val KEY_ADDRESS = "address"
        private const val KEY_NAME = "name"
        private const val RECONNECT_MS = 5_000L
    }
}
