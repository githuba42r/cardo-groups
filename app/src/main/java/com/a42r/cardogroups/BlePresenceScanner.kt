package com.a42r.cardogroups

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings

/**
 * Low-power BLE scan for one headset address. The Edge advertises (connectable, public address) while it can accept
 * a connection, so seeing it means "on and available" without touching the phone's classic audio profiles.
 */
@SuppressLint("MissingPermission")
class BlePresenceScanner(
    private val adapter: BluetoothAdapter,
    private val onSeen: () -> Unit,
    private val onLog: (String) -> Unit,
) {
    private var callback: ScanCallback? = null

    val isScanning: Boolean get() = callback != null

    @Synchronized
    fun start(address: String) {
        if (callback != null) return
        val scanner = adapter.bluetoothLeScanner ?: return
        val cb = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) = onSeen()

            override fun onScanFailed(errorCode: Int) {
                onLog("BLE scan failed ($errorCode)")
                synchronized(this@BlePresenceScanner) { callback = null }
            }
        }
        callback = cb
        scanner.startScan(
            listOf(ScanFilter.Builder().setDeviceAddress(address).build()),
            ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_POWER).build(),
            cb,
        )
    }

    @Synchronized
    fun stop() {
        val cb = callback ?: return
        callback = null
        runCatching { adapter.bluetoothLeScanner?.stopScan(cb) }
    }
}
