package com.a42r.cardogroups

/**
 * CAIP64 control packets, as sent by Cardo Connect 9.1 (BluetoothPacketControl):
 * [opcode 0x30][event hi][event lo][extra length][extra...]
 */
object CaipPackets {
    private const val OPCODE_CONTROL = 0x30
    private const val OPCODE_SERVICE_SET = 0x22

    private const val EVENT_GROUPING_START_MEMBER = 0x2100
    private const val EVENT_GROUPING_START_MASTER = 0x2101
    private const val EVENT_GROUPING_CLOSE = 0x2103
    private const val EVENT_GROUPING_ADD_RIDERS = 0x2104

    val startGroup = control(EVENT_GROUPING_START_MASTER)
    val joinGroup = control(EVENT_GROUPING_START_MEMBER)
    val addRiders = control(EVENT_GROUPING_ADD_RIDERS)
    val cancelGrouping = control(EVENT_GROUPING_CLOSE)

    /**
     * Subscribes to the headset's status services (SubscribeToServices): [opcode][agnostic bits 7,6,5,4,0 = 0xF1]
     * [specific bits 15..8 = 0xFF][specific bit 7 = 0x80]. This makes the headset push group role/members.
     */
    val subscribeToServices = byteArrayOf(OPCODE_SERVICE_SET.toByte(), 0xF1.toByte(), 0xFF.toByte(), 0x80.toByte())

    private fun control(event: Int, extra: ByteArray = ByteArray(0)): ByteArray =
        byteArrayOf(OPCODE_CONTROL.toByte(), (event shr 8).toByte(), event.toByte(), extra.size.toByte()) + extra

    fun hex(bytes: ByteArray): String = bytes.joinToString(" ") { "%02X".format(it) }
}
