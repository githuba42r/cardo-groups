package com.a42r.cardogroups

import android.bluetooth.BluetoothDevice

/** A link to a Cardo headset that carries CAIP packets. [connect] blocks until ready or throws. */
interface CardoTransport {
    val name: String
    val isConnected: Boolean
    fun connect(device: BluetoothDevice)
    fun send(packet: ByteArray)
    fun close()
}
