package com.a42r.cardogroups

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Caip9Test {
    private fun h(vararg v: Int) = ByteArray(v.size) { v[it].toByte() }

    /** A grouping-service frame: [9][len][0x82][5][?][sub][payloadLen][payload...]. */
    private fun grouping(sub: Int, payload: ByteArray) =
        h(9, 4 + payload.size, 0x82, 5, 0, sub, payload.size) + payload

    @Test
    fun packets() {
        assertEquals("03 00 00", CaipPackets.hex(Caip9Packets.getVersion))
        assertEquals("09 03 20 00 D1 00", CaipPackets.hex(Caip9Packets.startGroup))
        assertEquals("09 03 20 00 D0 00", CaipPackets.hex(Caip9Packets.joinGroup))
        assertEquals("09 03 20 00 D7 00", CaipPackets.hex(Caip9Packets.cancelGrouping))
        assertEquals("09 09 10 02 00 15 03 01 05 06 12 07", CaipPackets.hex(Caip9Packets.subscribe))
        assertEquals("09 03 25 04 01 03", CaipPackets.hex(Caip9Packets.getRider(3)))
    }

    @Test
    fun commandMarksPairing() {
        val session = Caip9Session { "AA" }
        val joined = session.onCommand(GroupCommand.JOIN, GroupState())
        assertTrue(joined.isPairing)
        assertEquals(GroupRole.MEMBER, joined.pairingRole)
        assertFalse(session.onCommand(GroupCommand.CANCEL, joined).isPairing)
    }

    @Test
    fun groupHeaderThenRiders() {
        val session = Caip9Session { "OWN" }
        // memberId 1, units 2, max 8, mask 12 34, riders 0b11 (ids 0 and 1), unicast 0
        val header = h(1, 2, 8, 0x12, 0x34, 0x00, 0x03, 0, 0)
        val first = session.onBytes(grouping(2, header), GroupState())
        assertEquals(2, first.state.groupSize)
        assertEquals(1, first.state.nodeId)
        assertEquals(GroupRole.MEMBER, first.state.groupRole)
        assertEquals("1234", first.state.callId)
        assertEquals(listOf("09 03 25 04 01 00", "09 03 25 04 01 01"), first.requests.map(CaipPackets::hex))
        assertFalse(first.state.isComplete)

        val leader = h(0xA1, 0xB2, 0xC3, 0, 0, 0, 0, 4) + "Dave".toByteArray()
        val self = h(0x01, 0x02, 0x03, 1, 0, 0, 0, 0)
        session.onBytes(grouping(3, leader), first.state)
        val done = session.onBytes(grouping(3, self), first.state)
        assertTrue(done.state.isComplete)
        assertEquals("A1:B2:C3", done.state.creatorAddress)
        assertEquals("Dave", done.state.names["A1:B2:C3"])
        assertEquals(listOf("A1:B2:C3", "OWN"), done.state.members.map { it.address })
        // Replay frames: header write and one rider write each.
        assertTrue(done.state.groupInfoHex!!.startsWith("09 0B 25 02 09 01 02 08 12 34 00 03"))
        assertEquals(2, done.state.memberFrames.size)
    }

    @Test
    fun noGroupWhenMaskIsAllOnes() {
        val session = Caip9Session { null }
        val update = session.onBytes(grouping(2, h(0, 1, 8, 0xFF, 0xFF, 0, 1, 0, 0)), GroupState())
        assertEquals(null, update.state.groupSize)
    }

    @Test
    fun framesSplitAcrossReads() {
        val session = Caip9Session { null }
        val frame = h(9, 3, 0x82, 1, 0, 9)
        assertEquals(null, session.onBytes(frame.copyOfRange(0, 4), GroupState()).battery)
        assertEquals(100, session.onBytes(frame.copyOfRange(4, 6), GroupState()).battery?.percent)
    }

    @Test
    fun settingsGiveModelAndSerial() {
        val session = Caip9Session { null }
        val records = h(0x10, 1, 29) + h(0x11, 4) + "PB12".toByteArray()
        val update = session.onBytes(h(9, records.size, 1) + records, GroupState())
        assertEquals("PT Slim", Caip9Models.fromHsType(update.hsType))
        assertEquals("PB12", update.serial)
        assertNotNull(update.state)
    }

    @Test
    fun activeGroupingIdleClearsGroup() {
        val session = Caip9Session { null }
        session.onBytes(grouping(2, h(0, 1, 8, 0x12, 0x34, 0, 1, 0, 0)), GroupState())
        // state service: [9][len][0x82][0][?][type][?][module 12, len 1, idle]
        val state = h(9, 7, 0x82, 0, 0, 3, 0, 12, 1, 0)
        val update = session.onBytes(state, GroupState())
        assertEquals(null, update.state.groupSize)
        assertEquals(GroupRole.IDLE, update.state.pairingRole)
    }
}
