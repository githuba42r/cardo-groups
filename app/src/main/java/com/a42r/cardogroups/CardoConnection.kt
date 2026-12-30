package com.a42r.cardogroups

import android.bluetooth.BluetoothDevice
import java.io.IOException

/**
 * Connects over the first transport that works, then subscribes to the headset's status services. [classic] is only
 * tried when the headset already has a classic link to the phone, so using it adds no audio profile connection.
 */
class CardoConnection(
    private val ble: CardoTransport,
    private val classic: CardoTransport,
    private val onLog: (String) -> Unit,
) {
    @Volatile private var active: CardoTransport? = null

    val isConnected: Boolean get() = active?.isConnected == true
    val transportName: String? get() = active?.takeIf { it.isConnected }?.name

    /** Blocks until connected; returns the transport name used. */
    @Synchronized
    fun connect(device: BluetoothDevice, classicLinkUp: Boolean = false): String {
        val transports = if (classicLinkUp) listOf(classic, ble) else listOf(ble)
        active?.takeIf { it.isConnected }?.let { return it.name }
        var lastError: IOException? = null
        for (t in transports) {
            val started = System.nanoTime()
            try {
                t.connect(device)
                t.send(CaipPackets.subscribeToServices)
                onLog("→ ${CaipPackets.hex(CaipPackets.subscribeToServices)} (subscribe)")
                onLog("Connected via ${t.name} in ${(System.nanoTime() - started) / 1_000_000} ms")
                active = t
                return t.name
            } catch (e: IOException) {
                onLog("${t.name} failed: ${e.message}")
                lastError = e
            }
        }
        throw lastError ?: IOException("No transport")
    }

    @Synchronized
    fun send(packet: ByteArray) {
        val t = active?.takeIf { it.isConnected } ?: throw IOException("Not connected")
        t.send(packet)
        onLog("→ ${CaipPackets.hex(packet)}")
    }

    @Synchronized
    fun close() {
        classic.close()
        ble.close()
        active = null
    }
}
