package com.a42r.cardogroups

/**
 * CAIP64 control packets, as sent by Cardo Connect 9.1 (BluetoothPacketControl):
 * [opcode 0x30][event hi][event lo][extra length][extra...]
 */
object CaipPackets {
    private const val OPCODE_CONTROL = 0x30
    private const val OPCODE_SERVICE_SET = 0x22
    private const val OPCODE_GET_FRIENDLY_NAME = 0x04
    private const val OPCODE_GET_SERIAL_NUMBER = 0x02
    private const val OPCODE_SET_FRIENDLY_NAME = 0x12

    /** The stock app limits the headset name to 15 characters. */
    const val MAX_NAME_LENGTH = 15

    private const val EVENT_GROUPING_START_MEMBER = 0x2100
    private const val EVENT_GROUPING_START_MASTER = 0x2101
    private const val EVENT_GROUPING_DELETE = 0x2102
    private const val EVENT_GROUPING_CLOSE = 0x2103
    private const val EVENT_GROUPING_ADD_RIDERS = 0x2104

    private const val OPCODE_MIC_STATE = 0xC4
    private const val EVENT_DMC_TOGGLE_MUTE = 0x2201

    /** Mutes or unmutes this headset's microphone ([OPCODE_MIC_STATE], 1 = mute). The headset echoes the new state. */
    fun micMute(muted: Boolean) = byteArrayOf(OPCODE_MIC_STATE.toByte(), if (muted) 1 else 0)

    /** Mutes or unmutes the group intercom (SetDMCMute: 1 = mute). The headset does not echo this one. */
    fun groupMute(muted: Boolean) = control(EVENT_DMC_TOGGLE_MUTE, byteArrayOf(if (muted) 1 else 0))

    private const val EVENT_FM_OFF = 0x2001
    private const val EVENT_A2DP_FM_TOGGLE = 0x2370

    /** Turns the radio off, which returns the headset to phone media. */
    val radioOff = control(EVENT_FM_OFF)

    /** Toggles between phone media and radio (what Cardo Connect's "fast switch from FM" sends). */
    val mediaRadioToggle = control(EVENT_A2DP_FM_TOGGLE)

    /** AVRCP play/pause toggle: starts the phone's music again after the headset left the radio. */
    val playPause = control(0x4040)

    val startGroup = control(EVENT_GROUPING_START_MASTER)
    val joinGroup = control(EVENT_GROUPING_START_MEMBER)
    val addRiders = control(EVENT_GROUPING_ADD_RIDERS)
    val cancelGrouping = control(EVENT_GROUPING_CLOSE)

    /** Deletes the group the headset is in; there is no way to name a different one. */
    val deleteGroup = control(EVENT_GROUPING_DELETE)

    /**
     * Subscribes to the headset's status services (SubscribeToServices): [opcode][agnostic bits 7,6,5,4,0 = 0xF1]
     * [specific bits 15..8 = 0xFF][specific bit 7 = 0x80]. This makes the headset push group role/members.
     */
    val subscribeToServices = byteArrayOf(OPCODE_SERVICE_SET.toByte(), 0xF1.toByte(), 0xFF.toByte(), 0x80.toByte())

    val getSerialNumber = byteArrayOf(OPCODE_GET_SERIAL_NUMBER.toByte())

    val getFriendlyName = byteArrayOf(OPCODE_GET_FRIENDLY_NAME.toByte())

    /** SetFriendlyName: [opcode 0x12][length][UTF-8 name]. The headset answers with an UpdateFriendlyName frame. */
    fun setFriendlyName(name: String): ByteArray {
        val bytes = name.take(MAX_NAME_LENGTH).toByteArray(Charsets.UTF_8)
        return byteArrayOf(OPCODE_SET_FRIENDLY_NAME.toByte(), bytes.size.toByte()) + bytes
    }

    /**
     * Acknowledge: [0xD1][acknowledged opcode][result 0 = OK][length 1][sequence]. The headset sends the next member-list
     * sequence only after the previous one is acknowledged.
     */
    fun acknowledgeSequence(opcode: Int, sequence: Int) =
        byteArrayOf(0xD1.toByte(), opcode.toByte(), 0, 1, sequence.toByte())

    fun fromHex(hex: String): ByteArray = hex.trim().split(" ").map { it.toInt(16).toByte() }.toByteArray()

    /** GetConfigParams for one parameter type: [opcode 0x00][count 1][type]. The reply is an UpdateParam (0x40) frame. */
    fun getParam(type: Int) = byteArrayOf(0x00, 1, type.toByte())

    /** SetParamsConfigs for one parameter: [opcode 0x10][length][type][payload], the payload exactly as the headset reported it. */
    fun setParam(type: Int, payload: ByteArray) = byteArrayOf(0x10, (1 + payload.size).toByte(), type.toByte()) + payload

    private fun control(event: Int, extra: ByteArray = ByteArray(0)): ByteArray =
        byteArrayOf(OPCODE_CONTROL.toByte(), (event shr 8).toByte(), event.toByte(), extra.size.toByte()) + extra

    fun hex(bytes: ByteArray): String = bytes.joinToString(" ") { "%02X".format(it) }
}
