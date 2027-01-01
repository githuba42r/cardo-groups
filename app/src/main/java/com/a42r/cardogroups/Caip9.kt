package com.a42r.cardogroups

/** A group action the user can ask for; each protocol turns it into its own packet. */
enum class GroupCommand { START, JOIN, ADD_RIDERS, CANCEL }

/**
 * CAIP9: the older protocol of the PACKTALK BOLD and SLIM (classic RFCOMM only). Layouts come from reading Cardo Connect
 * 9.1 (see docs/cardo-caip9-findings.md) and have NOT been tested against a real headset.
 *
 * Frame: [version 9][payload length][opcode][payload], no checksum.
 */
object Caip9Packets {
    private const val VERSION = 9
    private const val OPCODE_GET_SETTINGS = 0x01
    private const val OPCODE_REGISTER_SERVICES = 0x10
    private const val OPCODE_COMMAND = 0x20
    private const val OPCODE_GROUPING = 0x25

    fun frame(opcode: Int, payload: ByteArray = ByteArray(0), version: Int = VERSION): ByteArray =
        byteArrayOf(version.toByte(), payload.size.toByte(), opcode.toByte()) + payload

    private fun bytes(vararg v: Int) = ByteArray(v.size) { v[it].toByte() }

    /** GetVersion: the only frame whose version byte is 3. */
    val getVersion = frame(0x00, version = 3)

    /** GetSettings with no types: the headset answers with every setting (model, serial, ...). */
    val getSettings = frame(OPCODE_GET_SETTINGS)

    /** Subscribes to connectivity, state, friendly name, disconnect, battery, grouping, topology, FM sharing and unicast. */
    val subscribe = frame(OPCODE_REGISTER_SERVICES, bytes(0x02, 0x00, 0x15, 0x03, 0x01, 0x05, 0x06, 0x12, 0x07))

    private fun command(cmd: Int) = frame(OPCODE_COMMAND, bytes(0x00, cmd, 0x00))

    /** Starting a group and adding riders are the same command. */
    val startGroup = command(0xD1)
    val addRiders = command(0xD1)
    val joinGroup = command(0xD0)
    val cancelGrouping = command(0xD7)

    /** Deletes the group the headset is in. */
    val deleteGroup = command(0xD4)

    /** Toggles muting the group (a toggle, not a set: the app tracks the state itself). */
    val toggleGroupMute = command(0xF2)

    fun forCommand(command: GroupCommand): ByteArray = when (command) {
        GroupCommand.START -> startGroup
        GroupCommand.JOIN -> joinGroup
        GroupCommand.ADD_RIDERS -> addRiders
        GroupCommand.CANCEL -> cancelGrouping
    }

    /** Asks for one rider's record (address, capabilities and name). */
    fun getRider(id: Int) = frame(OPCODE_GROUPING, bytes(0x04, 0x01, id))

    /** Writes a group header, as received in a group-header report ([header] is its 9 payload bytes). */
    fun setGroupHeader(header: ByteArray) = frame(OPCODE_GROUPING, bytes(0x02, header.size) + header)

    /** Writes one rider, as received in a rider report ([record] is its payload). */
    fun setRider(record: ByteArray) = frame(OPCODE_GROUPING, bytes(0x03, record.size) + record)
}

/** What one read from a CAIP9 headset told us. */
data class Caip9Update(
    val state: GroupState,
    val battery: Battery? = null,
    /** HS type setting (28 = PACKTALK BOLD, 29 = PACKTALK SLIM). */
    val hsType: Int? = null,
    val serial: String? = null,
    /** The headset confirmed a group write (header or rider). */
    val groupWriteAck: Boolean = false,
    /** Frames to send in answer, such as rider requests. */
    val requests: List<ByteArray> = emptyList(),
    val log: List<String> = emptyList(),
)

/**
 * Turns CAIP9 frames into the same [GroupState] the CAIP64 decoder builds, so the screens, remembered groups and member
 * names work unchanged. Holds the pieces of the group as the headset reports them (header, riders).
 */
class Caip9Session(private val ownAddress: () -> String?) {
    private var buffer = ByteArray(0)
    private var header: ByteArray? = null
    private val riders = sortedMapOf<Int, ByteArray>()
    private var activeRole = GroupRole.UNKNOWN
    private var pairingRole: GroupRole? = null
    private var friendlyName: String? = null
    private var requested = emptySet<Int>()

    val isPairing: Boolean get() = pairingRole != null

    @Synchronized
    fun reset() {
        buffer = ByteArray(0)
        header = null
        riders.clear()
        activeRole = GroupRole.UNKNOWN
        pairingRole = null
        requested = emptySet()
    }

    /** Records what the user asked for, since the headset does not say when its pairing window opens or closes. */
    @Synchronized
    fun onCommand(command: GroupCommand, base: GroupState): GroupState {
        pairingRole = when (command) {
            GroupCommand.START, GroupCommand.ADD_RIDERS -> GroupRole.MASTER
            GroupCommand.JOIN -> GroupRole.MEMBER
            GroupCommand.CANCEL -> null
        }
        return build(base)
    }

    /** Ends a pairing window locally, for example after the 3 minute pairing timeout. */
    @Synchronized
    fun endPairing(base: GroupState): GroupState {
        pairingRole = null
        return build(base)
    }

    @Synchronized
    fun onBytes(bytes: ByteArray, base: GroupState): Caip9Update {
        buffer += bytes
        var battery: Battery? = null
        var hsType: Int? = null
        var serial: String? = null
        var ack = false
        val logs = mutableListOf<String>()
        while (buffer.size >= 3) {
            val length = (buffer[1].toInt() and 0xFF) + 3
            if (length == 3 || buffer.size < length) {
                if (length == 3) buffer = buffer.copyOfRange(3, buffer.size) else break
                continue
            }
            val frame = buffer.copyOfRange(0, length)
            buffer = buffer.copyOfRange(length, buffer.size)
            when (frame[2].toInt() and 0xFF) {
                OPCODE_SETTINGS -> settings(frame).let { (t, s) -> hsType = t ?: hsType; serial = s ?: serial }
                OPCODE_SERVICES -> {
                    val service = if (frame.size > 3) frame[3].toInt() and 0xFF else -1
                    when (service) {
                        SERVICE_STATE -> state(frame)
                        SERVICE_BATTERY -> if (frame.size > 5) battery = batteryOf(frame[5].toInt() and 0xFF)
                        SERVICE_NAME -> if (frame.size > 6) {
                            friendlyName = String(frame, 6, frame.size - 6, Charsets.UTF_8).filter { !it.isISOControl() }.ifEmpty { null }
                        }
                        SERVICE_GROUPING -> if (grouping(frame, logs)) ack = true
                    }
                }
            }
        }
        val requests = pendingRiderRequests()
        return Caip9Update(build(base), battery, hsType, serial, ack, requests, logs)
    }

    /** Module records of a state report: [type][length][data...] from byte 7. */
    private fun state(frame: ByteArray) {
        var i = 7
        while (i + 1 < frame.size) {
            val type = frame[i].toInt() and 0xFF
            val length = frame[i + 1].toInt() and 0xFF
            if (type == MODULE_ACTIVE_GROUPING && i + 2 < frame.size) {
                activeRole = when (frame[i + 2].toInt() and 0xFF) {
                    1 -> GroupRole.MEMBER
                    2 -> GroupRole.MASTER
                    else -> GroupRole.IDLE
                }
                when (activeRole) {
                    GroupRole.IDLE -> {
                        pairingRole = null
                        header = null
                        riders.clear()
                    }
                    // A member that has joined is no longer pairing; a leader stays open until stopped.
                    GroupRole.MEMBER -> if (pairingRole == GroupRole.MEMBER) pairingRole = null
                    else -> Unit
                }
            }
            i += 2 + length
        }
    }

    /** Grouping service: [5] sub-service, [6] length, payload from [7]. Returns true for a write acknowledgement. */
    private fun grouping(frame: ByteArray, logs: MutableList<String>): Boolean {
        if (frame.size < 7) return false
        val sub = frame[5].toInt() and 0xFF
        val length = frame[6].toInt() and 0xFF
        val payload = frame.copyOfRange(7, minOf(frame.size, 7 + length))
        when (sub) {
            SUB_HEADER -> if (payload.size >= 7) {
                header = payload
                val ids = riderIds(payload)
                riders.keys.retainAll(ids.toSet())
                if (ids.isEmpty()) header = null
            }
            SUB_RIDER -> if (payload.size >= 8) riders[payload[3].toInt() and 0xFF] = payload
            SUB_ACK -> return true
            SUB_RIDER_UPDATE -> if (payload.size >= 8) {
                val name = riderName(payload)
                if (payload.take(3).all { it.toInt() == 0 } && name in EVENT_NAMES) {
                    logs.add("Group event: $name")
                    if (name == "full" || name == "rejected") pairingRole = null
                } else {
                    riders[payload[3].toInt() and 0xFF] = payload
                }
            }
        }
        return false
    }

    private fun pendingRiderRequests(): List<ByteArray> {
        val h = header ?: return emptyList()
        val missing = riderIds(h).filter { it !in riders && it !in requested }
        requested = requested + missing
        return missing.map { Caip9Packets.getRider(it) }
    }

    private fun build(base: GroupState): GroupState {
        val h = header
        val own = ownAddress()
        val role = pairingRole
        val pairingState = base.copy(
            pairingRole = role ?: activeRole,
            pairingEvent = if (role != null) PairingEvent.START else PairingEvent.IDLE,
            friendlyName = friendlyName ?: base.friendlyName,
        )
        if (h == null || h.size < 7) {
            return pairingState.copy(
                groupSize = null, nodeId = null, creatorAddress = null, members = emptyList(), groupKey = null,
                groupInfoHex = null, memberFrames = emptyMap(), memberTotal = null,
            )
        }
        val nodeId = h[0].toInt() and 0xFF
        val ids = riderIds(h)
        val addresses = ids.associateWith { id ->
            when {
                id == nodeId && own != null -> own
                else -> riders[id]?.let(::riderAddress) ?: "r$id"
            }
        }
        val names = ids.mapNotNull { id ->
            val record = riders[id] ?: return@mapNotNull null
            if (id == nodeId) null else riderName(record).takeIf { it.isNotEmpty() }?.let { addresses.getValue(id) to it }
        }.toMap()
        val complete = ids.all { it in riders }
        return pairingState.copy(
            groupSize = ids.size,
            nodeId = nodeId,
            creatorAddress = addresses[0],
            members = ids.map { GroupMember(addresses.getValue(it), it) },
            names = base.names + names,
            groupKey = hexOf(h.copyOfRange(3, 5)).replace(" ", ""),
            groupInfoHex = hexOf(Caip9Packets.setGroupHeader(h.copyOf(9.coerceAtMost(h.size)))),
            memberFrames = if (complete) ids.associateWith { hexOf(Caip9Packets.setRider(riders.getValue(it))) } else emptyMap(),
            memberTotal = ids.size,
        )
    }

    private companion object {
        const val OPCODE_SETTINGS = 0x01
        const val OPCODE_SERVICES = 0x82
        const val SERVICE_STATE = 0
        const val SERVICE_BATTERY = 1
        const val SERVICE_GROUPING = 5
        const val SERVICE_NAME = 21
        const val MODULE_ACTIVE_GROUPING = 12
        const val SUB_HEADER = 2
        const val SUB_RIDER = 3
        const val SUB_ACK = 4
        const val SUB_RIDER_UPDATE = 5
        const val SETTING_HS_TYPE = 0x10
        const val SETTING_SERIAL = 0x11
        val EVENT_NAMES = setOf("joined", "rejected", "full")

        /** Rider ids in a group header: bits of the 16-bit riders mask (payload bytes 5 and 6). Empty means no group. */
        fun riderIds(header: ByteArray): List<Int> {
            if (header.size < 7) return emptyList()
            val mask = ((header[5].toInt() and 0xFF) shl 8) or (header[6].toInt() and 0xFF)
            val group = ((header[3].toInt() and 0xFF) shl 8) or (header[4].toInt() and 0xFF)
            if (group == 0 || group == 0xFFFF) return emptyList()
            return (0..15).filter { mask and (1 shl it) != 0 }
        }

        /** Rider record: [0..2] address, [3] id, [4..6] capabilities, [7] name length, [8..] name. */
        fun riderName(record: ByteArray): String {
            if (record.size < 8) return ""
            val length = minOf(record[7].toInt() and 0xFF, record.size - 8)
            return String(record, 8, length, Charsets.UTF_8).filter { !it.isISOControl() }
        }

        fun riderAddress(record: ByteArray) = record.take(3).joinToString(":") { "%02X".format(it) }

        fun hexOf(bytes: ByteArray) = bytes.joinToString(" ") { "%02X".format(it) }

        /** Levels the stock app knows: 0, 1, 3, 5, 7 and 9; the ones between map to the step below. */
        fun batteryOf(raw: Int): Battery {
            val percent = when {
                raw >= 9 -> 100
                raw >= 7 -> 80
                raw >= 5 -> 75
                raw >= 3 -> 50
                raw >= 1 -> 20
                else -> 0
            }
            return Battery(percent, charging = false)
        }

        /** Settings reply: records [type][length][data...] from byte 3. Returns the HS type and serial if present. */
        fun settings(frame: ByteArray): Pair<Int?, String?> {
            var type: Int? = null
            var serial: String? = null
            var i = 3
            while (i + 1 < frame.size) {
                val t = frame[i].toInt() and 0xFF
                val length = frame[i + 1].toInt() and 0xFF
                val end = minOf(frame.size, i + 2 + length)
                val data = frame.copyOfRange(minOf(i + 2, end), end)
                when (t) {
                    SETTING_HS_TYPE -> if (data.isNotEmpty()) type = data[0].toInt() and 0xFF
                    SETTING_SERIAL -> serial = String(data, Charsets.UTF_8).filter { !it.isISOControl() }.ifEmpty { null }
                }
                i += 2 + length
            }
            return type to serial
        }
    }
}

/** Model for the HS type values this app knows (Cardo Connect's HSTypeConfig). */
object Caip9Models {
    fun fromHsType(type: Int?): String? = when (type) {
        28 -> "PT Bold"
        29 -> "PT Slim"
        else -> null
    }

    /** Bold and Slim talk CAIP9; everything else this app supports talks CAIP64. */
    fun usesCaip9(model: String?): Boolean = model == "PT Bold" || model == "PT Slim"
}
