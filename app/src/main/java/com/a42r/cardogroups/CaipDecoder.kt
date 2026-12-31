package com.a42r.cardogroups

enum class GroupRole { UNKNOWN, IDLE, MEMBER, MASTER }

data class GroupMember(val address: String, val id: Int)

/** Group event codes from Cardo Connect's ActiveGroupEvent. */
object PairingEvent {
    const val IDLE = 0
    const val START = 1
    const val PASS = 2
    const val NEW_MEMBER = 3
    const val REJECTED = 4
    const val FULL = 5
}

/** What the headset has told us about its DMC group so far. */
data class GroupState(
    /** Role in a pairing procedure that is running right now (group event 0x63); IDLE when none. */
    val pairingRole: GroupRole = GroupRole.UNKNOWN,
    /** Event of the running pairing procedure (group event 0x63): see [PairingEvent]. */
    val pairingEvent: Int = 0,
    val groupSize: Int? = null,
    val nodeId: Int? = null,
    val creatorAddress: String? = null,
    val members: List<GroupMember> = emptyList(),
    val names: Map<String, String> = emptyMap(),
    /** The headset's own Bluetooth name, from UpdateFriendlyName (0x42). */
    val friendlyName: String? = null,
    /** The last group-info frame (0xD5) exactly as received, as hex; replayed to switch back to this group. */
    val groupInfoHex: String? = null,
    /** Member-list frames (0xD7) as received, by sequence number, as hex. */
    val memberFrames: Map<Int, String> = emptyMap(),
    /** Total member count announced by the member list. */
    val memberTotal: Int? = null,
    /** Identifies the group when there is no group-info frame to read it from (CAIP9). */
    val groupKey: String? = null,
) {
    /** The group's call id (group-info bytes 1..4), which identifies the group. */
    val callId: String?
        get() = groupKey ?: groupInfoHex?.split(" ")?.drop(1)?.take(4)?.joinToString("")?.takeIf { it.length == 8 }

    /** True once the whole group (info and every member) has been reported, so it can be remembered and replayed. */
    val isComplete: Boolean
        get() = groupInfoHex != null && memberTotal != null && memberTotal == groupSize &&
            members.size == memberTotal && memberFrames.isNotEmpty()

    /**
     * True while the headset is pairing as the leader (waiting for riders) or as a member (joining). The headset keeps
     * reporting its last pairing role after it stops (observed `63 80`), so a role with an idle event means finished.
     */
    val isPairing: Boolean
        get() = (pairingRole == GroupRole.MASTER || pairingRole == GroupRole.MEMBER) && pairingEvent != PairingEvent.IDLE

    /** Role in the stored group (node 0 is the creator), ignoring any pairing in progress. */
    val groupRole: GroupRole
        get() = if (groupSize != null && nodeId != null) {
            if (groupSize <= 1) GroupRole.IDLE else if (nodeId == 0) GroupRole.MASTER else GroupRole.MEMBER
        } else {
            pairingRole
        }

    /** Role to show: an active pairing wins, otherwise the stored group's role. */
    val role: GroupRole
        get() = if (isPairing) pairingRole else groupRole
}

/**
 * Decodes inbound CAIP64 frames into [GroupState]. Frame layouts come from Cardo Connect 9.1's
 * UpdateGroupEventService, DmcGroupInfoReceived and DmcGroupMemberListReceived, checked against replies captured
 * from a PACKTALK Edge. Frames carry no length byte, so [split] uses a per-opcode length table.
 */
/** Battery service (0x51): bit 7 is charging, bits 0..6 the percentage. */
data class Battery(val percent: Int, val charging: Boolean)

/** What the headset is playing. [state]: 1 stand-by, 4 phone music, 5 radio. */
data class MediaSource(val state: Int, val radioState: Int) {
    /** Only the state byte tells: after "radio off" the radio nibble can linger while the state is already stand-by. */
    val isRadio: Boolean get() = state == 5
}

/** One configuration block from an UpdateParam (0x40) frame when a single type was requested. */
class ConfigRecord(val type: Int, val payload: ByteArray)

object CaipDecoder {
    private const val OPCODE_BATTERY = 0x51
    private const val OPCODE_UPDATE_PARAM = 0x40

    private const val OPCODE_UPDATE_FRIENDLY_NAME = 0x42
    private const val OPCODE_UPDATE_SERIAL_NUMBER = 0x43
    const val OPCODE_ACKNOWLEDGE = 0xD1
    private const val OPCODE_DMC_EVENT = 0x63
    private const val OPCODE_DMC_GROUP_INFO = 0xD5
    private const val OPCODE_DMC_MEMBER_LIST = 0xD7
    private const val OPCODE_DMC_MEMBER_INFO = 0xD8

    private const val MEMBER_LENGTH = 7

    /** Total frame length per opcode, as seen from the headset. Member lists are variable and handled separately. */
    private val FRAME_LENGTHS = mapOf(
        0x22 to 11, 0x51 to 2, 0x5F to 5, 0x63 to 2, 0x64 to 6, 0x65 to 5, 0x67 to 4, 0x68 to 2, 0x69 to 2,
        0x50 to 7, 0x54 to 2, 0xC1 to 3, 0xC4 to 2, 0xC5 to 2, 0xD4 to 5, 0xD5 to 19, 0xDB to 2, 0xD8 to 29, 0xD9 to 8, 0xDA to 4,
    )

    fun decodeAll(state: GroupState, bytes: ByteArray): GroupState =
        split(bytes).fold(state) { s, frame -> apply(s, frame) }

    fun split(bytes: ByteArray): List<ByteArray> {
        val frames = mutableListOf<ByteArray>()
        var i = 0
        while (i < bytes.size) {
            val opcode = bytes[i].toInt() and 0xFF
            val length = when {
                opcode == OPCODE_UPDATE_PARAM && i + 1 < bytes.size -> 2 + (bytes[i + 1].toInt() and 0xFF)
                opcode == OPCODE_ACKNOWLEDGE && i + 1 < bytes.size ->
                    // [0xD1][acknowledged opcode][result], plus [length][sequence] for member lists and member info
                    if ((bytes[i + 1].toInt() and 0xFF) == OPCODE_DMC_MEMBER_LIST || (bytes[i + 1].toInt() and 0xFF) == OPCODE_DMC_MEMBER_INFO) 5 else 3
                opcode == OPCODE_UPDATE_SERIAL_NUMBER && i + 1 < bytes.size -> 2 + (bytes[i + 1].toInt() and 0xFF) + 6
                opcode == OPCODE_UPDATE_FRIENDLY_NAME && i + 1 < bytes.size -> 2 + (bytes[i + 1].toInt() and 0xFF)
                opcode == OPCODE_DMC_MEMBER_LIST && i + 3 < bytes.size ->
                    4 + MEMBER_LENGTH * (bytes[i + 3].toInt() and 0xFF)
                else -> FRAME_LENGTHS[opcode] ?: (bytes.size - i)
            }
            val end = minOf(i + length, bytes.size)
            frames.add(bytes.copyOfRange(i, end))
            i = end
        }
        return frames
    }

    fun apply(state: GroupState, frame: ByteArray): GroupState {
        if (frame.isEmpty()) return state
        return when (frame[0].toInt() and 0xFF) {
            OPCODE_UPDATE_FRIENDLY_NAME -> friendlyName(state, frame)
            OPCODE_DMC_EVENT -> if (frame.size >= 2) {
                val bitfield = frame[1].toInt() and 0xFF
                state.copy(pairingRole = pairingRoleOf(bitfield), pairingEvent = bitfield and 0x3F)
            } else {
                state
            }
            OPCODE_DMC_GROUP_INFO -> groupInfo(state, frame)
            OPCODE_DMC_MEMBER_LIST -> memberList(state, frame)
            OPCODE_DMC_MEMBER_INFO -> memberInfo(state, frame)
            else -> state
        }
    }

    /** Group event bitfield: top two bits are the role (0 idle, 1 member, 2 master), low six the event. */
    private fun pairingRoleOf(bitfield: Int): GroupRole = when ((bitfield and 0xC0) shr 6) {
        0 -> GroupRole.IDLE
        1 -> GroupRole.MEMBER
        2 -> GroupRole.MASTER
        else -> GroupRole.UNKNOWN
    }

    /** [1..4] call id, [5..8] capabilities, [9..14] creator address, [15] 3x channel, [16] 2x channel, [17] node id, [18] size. */
    private fun groupInfo(state: GroupState, frame: ByteArray): GroupState {
        if (frame.size < 19) return state
        return state.copy(
            groupInfoHex = hex(frame),
            groupSize = frame[18].toInt() and 0xFF,
            nodeId = frame[17].toInt() and 0xFF,
            creatorAddress = address(frame, 9),
        )
    }

    /** [1] sequence, [2] total members, [3] members in this packet, then 7 bytes each: 6-byte address and an id. */
    private fun memberList(state: GroupState, frame: ByteArray): GroupState {
        if (frame.size < 4) return state
        val sequence = frame[1].toInt() and 0xFF
        val inPacket = minOf(frame[3].toInt() and 0xFF, (frame.size - 4) / MEMBER_LENGTH)
        val parsed = (0 until inPacket).map { n ->
            val at = 4 + n * MEMBER_LENGTH
            GroupMember(address(frame, at), frame[at + 6].toInt() and 0xFF)
        }
        val merged = if (sequence == 0) parsed else (state.members + parsed).distinctBy { it.id }
        val frames = if (sequence == 0) mapOf(0 to hex(frame)) else state.memberFrames + (sequence to hex(frame))
        return state.copy(members = merged, memberFrames = frames, memberTotal = frame[2].toInt() and 0xFF)
    }

    /** [1..4] unknown, [5..10] member address, [11] name length, [12..] name. */
    private fun memberInfo(state: GroupState, frame: ByteArray): GroupState {
        if (frame.size < 12) return state
        val length = minOf(frame[11].toInt() and 0xFF, frame.size - 12)
        val name = String(frame, 12, length, Charsets.UTF_8).trimEnd('\u0000')
        return if (name.isEmpty()) state else state.copy(names = state.names + (address(frame, 5) to name))
    }

    /** The latest battery report in [bytes], if any. */
    fun battery(bytes: ByteArray): Battery? =
        split(bytes).lastOrNull { it.size >= 2 && (it[0].toInt() and 0xFF) == OPCODE_BATTERY }?.let {
            val value = it[1].toInt() and 0xFF
            Battery(percent = (value and 0x7F).coerceAtMost(100), charging = value and 0x80 != 0)
        }

    /** The serial number from UpdateSerialNumber: [0x43][length][serial][6-byte address]. Its first two letters give the model. */
    fun serialNumber(bytes: ByteArray): String? =
        split(bytes).lastOrNull { it.size >= 3 && (it[0].toInt() and 0xFF) == OPCODE_UPDATE_SERIAL_NUMBER }?.let {
            val length = minOf(it[1].toInt() and 0xFF, it.size - 2)
            String(it, 2, length, Charsets.UTF_8).filter { c -> !c.isISOControl() }.ifEmpty { null }
        }

    /**
     * The source the headset is playing, from the service-state report ([0x50][state][call][fm][station x2][group]):
     * state 4 is phone music, 5 is the radio; the high nibble of byte 3 is the radio's own state (0 = idle).
     */
    fun mediaSource(bytes: ByteArray): MediaSource? =
        split(bytes).lastOrNull { it.size >= 7 && (it[0].toInt() and 0xFF) == 0x50 }?.let {
            MediaSource(state = it[1].toInt() and 0xFF, radioState = (it[3].toInt() and 0xF0) shr 4)
        }

    /** The headset's microphone state from a mic report ([0xC4][state]): true when muted. */
    fun micMuted(bytes: ByteArray): Boolean? =
        split(bytes).lastOrNull { it.size >= 2 && (it[0].toInt() and 0xFF) == 0xC4 }?.let { it[1].toInt() != 0 }

    /** Config records in [bytes]: [0x40][length][type][payload...], for replies to a single-type request. */
    fun configRecords(bytes: ByteArray): List<ConfigRecord> =
        split(bytes).filter { it.size >= 3 && (it[0].toInt() and 0xFF) == OPCODE_UPDATE_PARAM }
            .map { ConfigRecord(it[2].toInt() and 0xFF, it.copyOfRange(3, it.size)) }

    private fun hex(frame: ByteArray) = frame.joinToString(" ") { "%02X".format(it) }

    /** Sequence numbers of the member-list frames in [bytes]; each must be acknowledged for the headset to send the next. */
    fun memberListSequences(bytes: ByteArray): List<Int> =
        split(bytes).filter { it.size >= 4 && (it[0].toInt() and 0xFF) == OPCODE_DMC_MEMBER_LIST }.map { it[1].toInt() and 0xFF }

    /** Opcodes the headset acknowledged in [bytes]. */
    fun acknowledgedOpcodes(bytes: ByteArray): List<Int> =
        split(bytes).filter { it.size >= 3 && (it[0].toInt() and 0xFF) == OPCODE_ACKNOWLEDGE && it[2].toInt() == 0 }
            .map { it[1].toInt() and 0xFF }

    /** Addresses arrive least-significant byte first; show them the way Android does. */
    private fun address(frame: ByteArray, at: Int): String =
        (5 downTo 0).joinToString(":") { "%02X".format(frame[at + it]) }

    /** UpdateFriendlyName: [0x42][length][UTF-8 name]; control characters are dropped as the stock app does. */
    private fun friendlyName(state: GroupState, frame: ByteArray): GroupState {
        if (frame.size < 2) return state
        val length = minOf(frame[1].toInt() and 0xFF, frame.size - 2)
        val name = String(frame, 2, length, Charsets.UTF_8).filter { !it.isISOControl() }
        return state.copy(friendlyName = name.ifEmpty { null })
    }
}
