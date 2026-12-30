package com.a42r.cardogroups

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid

/** One-shot BLE scan for Cardo headsets that are advertising, whether or not they are paired to this phone. */
@SuppressLint("MissingPermission")
class CardoDiscovery(private val adapter: BluetoothAdapter) {
    data class Found(val device: BluetoothDevice, val name: String?)

    fun scan(durationMs: Long, onDone: (List<Found>) -> Unit) {
        val scanner = adapter.bluetoothLeScanner
        if (scanner == null) {
            onDone(emptyList())
            return
        }
        val found = linkedMapOf<String, Found>()
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val name = result.scanRecord?.deviceName ?: result.device.name
                found[result.device.address] = Found(result.device, name)
            }
        }
        scanner.startScan(
            listOf(ScanFilter.Builder().setServiceUuid(ParcelUuid(BleTransport.CAIP_BLE_SERVICE)).build()),
            ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(),
            callback,
        )
        Handler(Looper.getMainLooper()).postDelayed({
            runCatching { scanner.stopScan(callback) }
            onDone(found.values.toList())
        }, durationMs)
    }
}
