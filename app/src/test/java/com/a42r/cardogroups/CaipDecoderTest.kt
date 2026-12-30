package com.a42r.cardogroups

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test

/** Frames below were captured from a PACKTALK Edge that is member (node 2) of a group of 9. */
class CaipDecoderTest {
    private fun bytes(hex: String) = hex.split(" ").map { it.toInt(16).toByte() }.toByteArray()

    private val groupInfo = bytes("D5 52 21 00 00 33 0F 00 00 99 59 99 9B 0A 00 07 01 02 09")
    private val memberList = bytes(
        "D7 00 09 03 99 59 99 9B 0A 00 00 91 AF AC 9B 0A 00 01 33 54 99 9B 0A 00 02",
    )
    private val memberInfo = bytes(
        "D8 E9 9F D0 1F 33 54 99 9B 0A 00 07 50 54 20 45 44 47 45 00 00 00 00 00 00 00 00 00 00",
    )

    @Test fun groupInfoGivesSizeNodeAndCreator() {
        val s = CaipDecoder.apply(GroupState(), groupInfo)
        assertEquals(9, s.groupSize)
        assertEquals(2, s.nodeId)
        assertEquals("00:0A:9B:99:59:99", s.creatorAddress)
    }

    @Test fun nonZeroNodeInAGroupIsMember() =
        assertEquals(GroupRole.MEMBER, CaipDecoder.apply(GroupState(), groupInfo).role)

    @Test fun nodeZeroIsGroupLeader() {
        val leader = groupInfo.copyOf().also { it[17] = 0 }
        assertEquals(GroupRole.MASTER, CaipDecoder.apply(GroupState(), leader).role)
    }

    @Test fun memberListGivesAddressesAndIds() {
        val s = CaipDecoder.apply(GroupState(), memberList)
        assertEquals(listOf(0, 1, 2), s.members.map { it.id })
        assertEquals("00:0A:9B:99:54:33", s.members[2].address)
    }

    @Test fun memberInfoGivesName() =
        assertEquals("PT EDGE", CaipDecoder.apply(GroupState(), memberInfo).names["00:0A:9B:99:54:33"])

    @Test fun idleEventWithoutGroupInfoIsNotInAGroup() =
        assertEquals(GroupRole.IDLE, CaipDecoder.apply(GroupState(), bytes("63 00")).role)

    @Test fun activePairingRoleOverridesStoredRole() {
        val inGroup = CaipDecoder.apply(GroupState(), groupInfo)
        assertEquals(GroupRole.MASTER, CaipDecoder.apply(inGroup, bytes("63 81")).role)
        assertEquals(GroupRole.MEMBER, CaipDecoder.apply(inGroup, bytes("63 00")).role)
    }

    @Test fun startEventAsLeaderIsPairing() {
        val s = CaipDecoder.apply(GroupState(), bytes("63 81"))
        assertEquals(true, s.isPairing)
        assertEquals(PairingEvent.START, s.pairingEvent)
        assertEquals(GroupRole.MASTER, s.role)
    }

    @Test fun joiningAsMemberIsPairingAndRejectedIsReported() {
        val s = CaipDecoder.apply(GroupState(), bytes("63 44"))
        assertEquals(true, s.isPairing)
        assertEquals(GroupRole.MEMBER, s.pairingRole)
        assertEquals(PairingEvent.REJECTED, s.pairingEvent)
    }

    @Test fun stoppedLeaderReplyWithIdleEventIsNotPairing() {
        val stopped = CaipDecoder.apply(CaipDecoder.apply(GroupState(), bytes("63 81")), bytes("63 80"))
        assertEquals(false, stopped.isPairing)
    }

    @Test fun idleEventEndsPairing() {
        val pairing = CaipDecoder.apply(GroupState(), bytes("63 81"))
        assertEquals(false, CaipDecoder.apply(pairing, bytes("63 00")).isPairing)
    }

    @Test fun storedRoleIgnoresPairingInProgress() {
        val inGroup = CaipDecoder.apply(GroupState(), groupInfo)
        val pairingAsLeader = CaipDecoder.apply(inGroup, bytes("63 81"))
        assertEquals(GroupRole.MASTER, pairingAsLeader.role)
        assertEquals(GroupRole.MEMBER, pairingAsLeader.groupRole)
    }

    @Test fun splitsFramesConcatenatedInOneRead() {
        val read = bytes("C1 01 00") + groupInfo + memberList
        val frames = CaipDecoder.split(read)
        assertEquals(listOf(0xC1, 0xD5, 0xD7), frames.map { it[0].toInt() and 0xFF })
        assertEquals(2, CaipDecoder.decodeAll(GroupState(), read).nodeId)
    }

    @Test fun unknownOpcodeKeepsRestOfReadAsOneFrame() =
        assertEquals(1, CaipDecoder.split(bytes("7F 01 02 03")).size)

    @Test fun shortFramesAreIgnored() {
        val s = GroupState(groupSize = 4)
        assertEquals(s, CaipDecoder.apply(s, bytes("63")))
        assertEquals(s, CaipDecoder.apply(s, bytes("D5 01")))
        assertEquals(s, CaipDecoder.apply(s, ByteArray(0)))
    }

    @Test
    fun decodesFriendlyNameBetweenOtherFrames() {
        val name = "PT EDGE".toByteArray()
        val bytes = byteArrayOf(0x63, 0x00, 0x42, name.size.toByte()) + name + byteArrayOf(0x63, 0x81.toByte())
        val state = CaipDecoder.decodeAll(GroupState(), bytes)
        assertEquals("PT EDGE", state.friendlyName)
        assertEquals(GroupRole.MASTER, state.pairingRole)
    }

    private fun frame(hex: String) = CaipPackets.fromHex(hex)

    @Test
    fun keepsRawFramesAndKnowsWhenAGroupIsComplete() {
        val info = "D5 52 21 00 00 33 0F 00 00 99 59 99 9B 0A 00 07 01 02 02"
        val list = "D7 00 02 02 99 59 99 9B 0A 00 00 91 AF AC 9B 0A 00 01"
        val state = CaipDecoder.decodeAll(GroupState(), frame(info) + frame(list))
        assertEquals(info, state.groupInfoHex)
        assertEquals("52210000", state.callId)
        assertTrue(state.isComplete)
    }

    @Test
    fun partialMemberListIsNotComplete() {
        val info = "D5 52 21 00 00 33 0F 00 00 99 59 99 9B 0A 00 07 01 02 09"
        val list = "D7 00 09 01 99 59 99 9B 0A 00 00"
        val state = CaipDecoder.decodeAll(GroupState(), frame(info) + frame(list))
        assertFalse(state.isComplete)
    }

    @Test
    fun laterSequencesAreMergedAndKept() {
        val info = "D5 52 21 00 00 33 0F 00 00 99 59 99 9B 0A 00 07 01 02 02"
        val first = "D7 00 02 01 99 59 99 9B 0A 00 00"
        val second = "D7 01 02 01 91 AF AC 9B 0A 00 01"
        val state = CaipDecoder.decodeAll(GroupState(), frame(info) + frame(first) + frame(second))
        assertEquals(2, state.memberFrames.size)
        assertTrue(state.isComplete)
    }

    @Test
    fun readsAcknowledgements() {
        assertEquals(listOf(0xD5), CaipDecoder.acknowledgedOpcodes(frame("D1 D5 00")))
        assertEquals(listOf(0xD7, 0xD5), CaipDecoder.acknowledgedOpcodes(frame("D1 D7 00 01 00 D1 D5 00")))
    }

    @Test
    fun memberListSequencesAreFound() {
        assertEquals(listOf(0), CaipDecoder.memberListSequences(frame("D7 00 09 01 99 59 99 9B 0A 00 00")))
    }

    @Test
    fun readsTheBattery() {
        assertEquals(Battery(100, true), CaipDecoder.battery(frame("51 E4")))
        assertEquals(Battery(63, false), CaipDecoder.battery(frame("51 3F")))
        assertEquals(null, CaipDecoder.battery(frame("63 00")))
    }

    @Test
    fun readsConfigRecordsAndKeepsLaterFrames() {
        val bytes = frame("40 04 00 11 22 33 63 00")
        val record = CaipDecoder.configRecords(bytes).single()
        assertEquals(0, record.type)
        assertEquals("11 22 33", CaipPackets.hex(record.payload))
        assertEquals(GroupRole.IDLE, CaipDecoder.decodeAll(GroupState(), bytes).pairingRole)
    }
}
