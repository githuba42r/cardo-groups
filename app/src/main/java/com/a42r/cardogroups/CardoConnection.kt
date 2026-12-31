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
    /** Classic RFCOMM as the PACKTALK BOLD and SLIM (CAIP9) need it: their only transport. */
    private val classic9: CardoTransport,
    private val onLog: (String) -> Unit,
) {
    @Volatile private var active: CardoTransport? = null

    val isConnected: Boolean get() = active?.isConnected == true
    val transportName: String? get() = active?.takeIf { it.isConnected }?.name

    /** Blocks until connected; returns the transport name used. */
    @Synchronized
    fun connect(device: BluetoothDevice, classicLinkUp: Boolean = false, caip9: Boolean = false): String {
        val transports = when {
            caip9 -> listOf(classic9)
            classicLinkUp -> listOf(classic, ble)
            else -> listOf(ble)
        }
        active?.takeIf { it.isConnected }?.let { return it.name }
        var lastError: IOException? = null
        for (t in transports) {
            val started = System.nanoTime()
            try {
                t.connect(device)
                if (caip9) {
                    for (packet in listOf(Caip9Packets.getVersion, Caip9Packets.getSettings)) {
                        t.send(packet)
                        onLog("→ ${CaipPackets.hex(packet)}")
                    }
                    Thread.sleep(500)
                    t.send(Caip9Packets.subscribe)
                    onLog("→ ${CaipPackets.hex(Caip9Packets.subscribe)} (subscribe)")
                } else {
                    t.send(CaipPackets.subscribeToServices)
                    onLog("→ ${CaipPackets.hex(CaipPackets.subscribeToServices)} (subscribe)")
                }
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
        classic9.close()
        ble.close()
        active = null
    }
}
