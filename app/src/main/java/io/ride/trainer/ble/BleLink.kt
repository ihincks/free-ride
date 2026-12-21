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

data class FoundDevice(
    val address: String,
    val name: String?,
    val rssi: Int,
    val services: List<UUID>,
)

enum class Link { Disconnected, Connecting, Connected }

data class LinkStatus(
    val link: Link = Link.Disconnected,
    val name: String? = null,
    val address: String? = null,
    /** Service names found on the device, for the diagnostics card. */
    val services: List<String> = emptyList(),
    /** Which data source we subscribed to, e.g. FTMS. */
    val source: String? = null,
    /** Last raw packet per characteristic, hex. */
    val raw: Map<String, String> = emptyMap(),
    val error: String? = null,
)

/**
 * One remembered BLE device: scanning, connecting, reconnecting and subscribing.
 * Subclasses choose what to subscribe to and parse the notifications.
 */
@SuppressLint("MissingPermission") // Permissions are requested in MainActivity before use.
abstract class BleLink(private val context: Context, prefsName: String) {

    /** What [chooseSubscriptions] returns: characteristics in subscription order, and the source name. */
    protected class Subscriptions(
        val characteristics: List<BluetoothGattCharacteristic>,
        val source: String?,
        val error: String?,
    )

    /** Whether a scanned device is probably what this link is for. Those are listed first. */
    abstract fun isLikely(d: FoundDevice): Boolean

    protected abstract fun chooseSubscriptions(g: BluetoothGatt): Subscriptions

    /** A notification or indication arrived. [now] is elapsedRealtime. */
    protected abstract fun onData(uuid: UUID, value: ByteArray, now: Long)

    /** The connection closed or is being replaced: clear live values. */
    protected abstract fun onReset()

    private val adapter get() = context.getSystemService(BluetoothManager::class.java)?.adapter
    private val prefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
    private val main = Handler(Looper.getMainLooper())
    private val tag = "BleLink[$prefsName]"

    private val _scanResults = MutableStateFlow<List<FoundDevice>>(emptyList())
    val scanResults: StateFlow<List<FoundDevice>> = _scanResults.asStateFlow()
    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()
    private val _status = MutableStateFlow(LinkStatus())
    val status: StateFlow<LinkStatus> = _status.asStateFlow()

    val savedAddress: String? get() = prefs.getString(KEY_ADDRESS, null)
    val savedName: String? get() = prefs.getString(KEY_NAME, null)

    private var gatt: BluetoothGatt? = null
    private var wantConnected = false
    /** BIKE-16: the link was let go in the background and should come back with the app. */
    private var released = false
    private val pending = ArrayDeque<BluetoothGattCharacteristic>()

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
                    .sortedWith(compareByDescending<FoundDevice> { isLikely(it) }.thenByDescending { it.rssi })
            }
        }

        override fun onScanFailed(errorCode: Int) {
            _scanning.value = false
            _status.update { it.copy(error = "Scan failed (code $errorCode)") }
        }
    }

    private val scanTimeout = Runnable { stopScan() }

    fun startScan() {
        val scanner = adapter?.takeIf { it.isEnabled }?.bluetoothLeScanner
        if (scanner == null) {
            _status.update { it.copy(error = "Bluetooth is off") }
            return
        }
        _scanResults.value = emptyList()
        // No service filter (BIKE-1, HR-1): devices may not advertise their services.
        scanner.startScan(null, ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), scanCallback)
        _scanning.value = true
        main.removeCallbacks(scanTimeout)
        main.postDelayed(scanTimeout, SCAN_MS)
    }

    fun stopScan() {
        if (!_scanning.value) return
        main.removeCallbacks(scanTimeout)
        adapter?.bluetoothLeScanner?.stopScan(scanCallback)
        _scanning.value = false
    }

    // ---- Connection ----

    fun connect(address: String, name: String? = null) {
        released = false
        stopScan()
        closeGatt()
        val device: BluetoothDevice = adapter?.getRemoteDevice(address) ?: return
        wantConnected = true
        prefs.edit().putString(KEY_ADDRESS, address).putString(KEY_NAME, name ?: savedName).apply()
        _status.value = LinkStatus(link = Link.Connecting, name = name ?: savedName, address = address)
        gatt = device.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE)
    }

    fun connectSaved() {
        if (_status.value.link != Link.Disconnected) return
        savedAddress?.let { connect(it, savedName) }
    }

    fun disconnect() {
        released = false
        wantConnected = false
        main.removeCallbacksAndMessages(null)
        stopScan()
        closeGatt()
        _status.update { LinkStatus(name = it.name, address = it.address) }
    }

    /**
     * BIKE-16: lets the link go, stopping any retries, if it's connected or trying to be. [resume] brings it back.
     * A link the rider disconnected isn't affected.
     */
    fun release() {
        if (!wantConnected) return
        disconnect()
        released = true
    }

    /** BIKE-16: reconnects a link that [release] let go. */
    fun resume() {
        if (!released) return
        released = false
        connectSaved()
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
        onReset()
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
                    pending.clear()
                    onReset()
                    _status.update {
                        it.copy(link = Link.Disconnected, error = if (status != 0) "Disconnected (status $status)" else null)
                    }
                    if (wantConnected) {
                        // Device turned off or went out of range: keep trying quietly (BIKE-5, HR-2).
                        val address = g.device.address
                        main.postDelayed({ if (wantConnected) connect(address) }, RECONNECT_MS)
                    }
                }
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            if (g != gatt) return
            val subs = chooseSubscriptions(g)
            _status.update {
                it.copy(
                    link = Link.Connected,
                    services = g.services.map { s -> Gatt.describe(s.uuid) },
                    source = subs.source,
                    error = subs.error,
                )
            }
            pending.clear()
            subs.characteristics.forEach { pending.addLast(it) }
            subscribeNext(g)
        }

        override fun onDescriptorWrite(g: BluetoothGatt, d: BluetoothGattDescriptor, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                Log.w(tag, "Subscribe to ${d.characteristic.uuid} failed: $status")
            }
            subscribeNext(g)
        }

        override fun onCharacteristicChanged(g: BluetoothGatt, ch: BluetoothGattCharacteristic, value: ByteArray) {
            _status.update { it.copy(raw = it.raw + (Gatt.describe(ch.uuid) to value.toHex())) }
            onData(ch.uuid, value, SystemClock.elapsedRealtime())
        }
    }

    /** Android allows one GATT operation at a time, so subscriptions go through a queue (BIKE-8). */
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

    companion object {
        private const val KEY_ADDRESS = "address"
        private const val KEY_NAME = "name"
        private const val RECONNECT_MS = 5_000L
        private const val SCAN_MS = 20_000L
    }
}
