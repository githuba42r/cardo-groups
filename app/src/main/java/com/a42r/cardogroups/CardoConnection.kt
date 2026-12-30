package com.a42r.cardogroups

import android.bluetooth.BluetoothDevice
import java.io.IOException

/** Connects over the first transport that works, then subscribes to the headset's status services. */
class CardoConnection(
    private val transports: List<CardoTransport>,
    private val onLog: (String) -> Unit,
) {
    @Volatile private var active: CardoTransport? = null

    val isConnected: Boolean get() = active?.isConnected == true
    val transportName: String? get() = active?.takeIf { it.isConnected }?.name

    /** Blocks until connected; returns the transport name used. */
    @Synchronized
    fun connect(device: BluetoothDevice): String {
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
        transports.forEach { it.close() }
        active = null
    }
}
