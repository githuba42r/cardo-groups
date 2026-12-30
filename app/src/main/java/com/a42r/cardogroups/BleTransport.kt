package com.a42r.cardogroups

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.Build
import java.io.IOException
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * BLE GATT link to a Cardo headset (same CAIP protocol as RFCOMM). Characteristic UUIDs are from
 * Cardo Connect's BLEService: write CD007F81, notify CD007F82, MTU 64.
 */
@SuppressLint("MissingPermission")
/** The headset rejected a write because the link is not encrypted; Android starts pairing and the write can be retried. */
class PairingRequiredException : IOException("Pairing required")

class BleTransport(
    private val context: Context,
    private val onLog: (String) -> Unit,
    private val onData: (ByteArray) -> Unit,
    private val onClosed: () -> Unit,
) : CardoTransport {
    private var gatt: BluetoothGatt? = null
    private var writeChar: BluetoothGattCharacteristic? = null
    @Volatile private var ready = false
    @Volatile private var failure: String? = null
    @Volatile private var writeLatch: CountDownLatch? = null
    @Volatile private var writeStatus = -1
    private var latch = CountDownLatch(1)

    override val name = "BLE"
    override val isConnected: Boolean get() = ready

    @Synchronized
    override fun connect(device: BluetoothDevice) {
        if (ready) return
        close()
        ready = false
        failure = null
        latch = CountDownLatch(1)
        gatt = device.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE)
        if (!latch.await(CONNECT_TIMEOUT_S, TimeUnit.SECONDS)) {
            close()
            throw IOException("BLE connect timed out")
        }
        failure?.let {
            close()
            throw IOException(it)
        }
    }

    override fun send(packet: ByteArray) {
        val latch = CountDownLatch(1)
        synchronized(this) { issueWrite(packet, latch) }
        if (!latch.await(WRITE_TIMEOUT_S, TimeUnit.SECONDS)) throw IOException("BLE write timed out")
        when (writeStatus) {
            BluetoothGatt.GATT_SUCCESS -> Unit
            GATT_INSUFFICIENT_AUTHENTICATION, GATT_INSUFFICIENT_ENCRYPTION -> throw PairingRequiredException()
            else -> throw IOException("BLE write failed (status $writeStatus)")
        }
    }

    private fun issueWrite(packet: ByteArray, latch: CountDownLatch) {
        val g = gatt
        val c = writeChar
        if (!ready || g == null || c == null) throw IOException("Not connected")
        writeStatus = -1
        writeLatch = latch
        val ok = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            g.writeCharacteristic(c, packet, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT) == 0
        } else {
            @Suppress("DEPRECATION")
            run {
                c.value = packet
                c.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                g.writeCharacteristic(c)
            }
        }
        if (!ok) throw IOException("BLE write rejected")
    }

    @Synchronized
    override fun close() {
        ready = false
        writeChar = null
        runCatching { gatt?.close() }
        gatt = null
    }

    private fun fail(reason: String) {
        failure = reason
        latch.countDown()
    }

    private val callback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                g.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH)
                g.requestMtu(MTU)
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                val wasReady = ready
                if (!wasReady) {
                    onLog("BLE GATT status $status")
                    fail("BLE disconnected (status $status)")
                }
                close()
                if (wasReady) onClosed()
            }
        }

        override fun onMtuChanged(g: BluetoothGatt, mtu: Int, status: Int) {
            g.discoverServices()
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            val chars = g.services.flatMap { it.characteristics }
            val write = chars.firstOrNull { it.uuid == WRITE_UUID }
            val notify = chars.firstOrNull { it.uuid == NOTIFY_UUID }
            if (write == null || notify == null) {
                fail("CAIP characteristics not found")
                return
            }
            writeChar = write
            onLog("BLE write props 0x%02X, notify props 0x%02X".format(write.properties, notify.properties))
            g.setCharacteristicNotification(notify, true)
            val cccd = notify.getDescriptor(CCCD_UUID)
            if (cccd == null) {
                fail("Notify descriptor missing")
                return
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                g.writeDescriptor(cccd, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
            } else {
                @Suppress("DEPRECATION")
                run {
                    cccd.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                    g.writeDescriptor(cccd)
                }
            }
        }

        override fun onCharacteristicWrite(g: BluetoothGatt, c: BluetoothGattCharacteristic, status: Int) {
            onLog("BLE write status $status")
            writeStatus = status
            writeLatch?.countDown()
        }

        override fun onDescriptorWrite(g: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                ready = true
                latch.countDown()
            } else {
                fail("Enabling notifications failed (status $status)")
            }
        }

        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray) {
            onData(value)
        }

        @Deprecated("Pre-33 callback")
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                @Suppress("DEPRECATION")
                onData(c.value ?: ByteArray(0))
            }
        }
    }

    companion object {
        private const val MTU = 64
        private const val WRITE_TIMEOUT_S = 60L
        private const val GATT_INSUFFICIENT_AUTHENTICATION = 5
        private const val GATT_INSUFFICIENT_ENCRYPTION = 15
        val CAIP_BLE_SERVICE: UUID = UUID.fromString("CD007F83-8B0B-11E6-AE22-56B6B6499611")
        private const val CONNECT_TIMEOUT_S = 8L
        val WRITE_UUID: UUID = UUID.fromString("CD007F81-8B0B-11E6-AE22-56B6B6499611")
        val NOTIFY_UUID: UUID = UUID.fromString("CD007F82-8B0B-11E6-AE22-56B6B6499611")
        private val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    }
}
