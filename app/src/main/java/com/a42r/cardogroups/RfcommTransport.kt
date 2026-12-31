package com.a42r.cardogroups

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import java.io.IOException
import java.util.UUID

/** Classic RFCOMM link to a Cardo headset. */
@SuppressLint("MissingPermission")
class RfcommTransport(
    private val onData: (ByteArray) -> Unit,
    private val onClosed: () -> Unit,
    private val uuids: List<UUID> = CAIP_UUIDS,
    /** Tried after the UUIDs fail, as Cardo Connect does for CAIP9 headsets (it dials this channel without SDP). */
    private val fallbackChannel: Int? = null,
) : CardoTransport {
    private var socket: BluetoothSocket? = null

    override val name = "RFCOMM"
    override val isConnected: Boolean get() = socket?.isConnected == true

    @Synchronized
    override fun connect(device: BluetoothDevice) {
        if (isConnected) return
        close()
        // Never dial a fixed channel: on the PACKTALK Edge channel 12 is the hands-free profile, not CAIP.
        var failure: IOException? = null
        val s = uuids.firstNotNullOfOrNull { uuid ->
            try {
                device.createInsecureRfcommSocketToServiceRecord(uuid).also { it.connect() }
            } catch (e: IOException) {
                failure = e
                null
            }
        } ?: fallbackChannel?.let { channel ->
            try {
                val create = device.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
                (create.invoke(device, channel) as BluetoothSocket).also { it.connect() }
            } catch (e: Exception) {
                failure = (e as? IOException) ?: IOException("RFCOMM channel $channel: ${e.message}")
                null
            }
        } ?: throw (failure ?: IOException("No CAIP service"))
        socket = s
        Thread({ readLoop(s) }, "cardo-read").start()
    }

    @Synchronized
    override fun send(packet: ByteArray) {
        val out = socket?.outputStream ?: throw IOException("Not connected")
        out.write(packet)
        out.flush()
    }

    @Synchronized
    override fun close() {
        runCatching { socket?.close() }
        socket = null
    }

    private fun readLoop(s: BluetoothSocket) {
        val buf = ByteArray(1024)
        try {
            while (true) {
                val n = s.inputStream.read(buf)
                if (n < 0) break
                onData(buf.copyOf(n))
            }
        } catch (_: IOException) {
        }
        close()
        onClosed()
    }

    companion object {
        // CD007F80 is the stock app's CAIP64 RFCOMM UUID; the Edge's SDP record lists CD007F83.
        val CAIP_UUIDS: List<UUID> = listOf(
            UUID.fromString("CD007F80-8B0B-11E6-AE22-56B6B6499611"),
            UUID.fromString("CD007F83-8B0B-11E6-AE22-56B6B6499611"),
        )

        /** The service UUID the stock app falls back to for CAIP9 headsets (PACKTALK BOLD and SLIM). */
        val CAIP9_UUIDS: List<UUID> = listOf(UUID.fromString("CD007F85-8B0B-11E6-AE22-56B6B6499611"))
        const val CAIP9_CHANNEL = 12
    }
}
