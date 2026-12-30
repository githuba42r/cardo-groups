package com.a42r.cardogroups

import org.junit.Assert.assertEquals
import org.junit.Test

class CaipPacketsTest {
    @Test fun startGroupIsGroupingStartMaster() = assertEquals("30 21 01 00", CaipPackets.hex(CaipPackets.startGroup))
    @Test fun joinGroupIsGroupingStartMember() = assertEquals("30 21 00 00", CaipPackets.hex(CaipPackets.joinGroup))
    @Test fun addRidersIsGroupingAddRiders() = assertEquals("30 21 04 00", CaipPackets.hex(CaipPackets.addRiders))
    @Test fun cancelIsGroupingClose() = assertEquals("30 21 03 00", CaipPackets.hex(CaipPackets.cancelGrouping))

    @Test
    fun setFriendlyNameIsOpcodeLengthAndUtf8() {
        assertEquals("12 05 52 69 64 65 72", CaipPackets.hex(CaipPackets.setFriendlyName("Rider")))
    }

    @Test
    fun setFriendlyNameIsLimitedTo15Characters() {
        assertEquals(2 + 15, CaipPackets.setFriendlyName("a".repeat(30)).size)
    }

    @Test
    fun getFriendlyNameIsJustTheOpcode() {
        assertEquals("04", CaipPackets.hex(CaipPackets.getFriendlyName))
    }

    @Test
    fun acknowledgeSequenceMatchesTheStockFormat() {
        assertEquals("D1 D7 00 01 02", CaipPackets.hex(CaipPackets.acknowledgeSequence(0xD7, 2)))
    }

    @Test
    fun hexRoundTrips() {
        assertEquals("D5 52 0A", CaipPackets.hex(CaipPackets.fromHex("D5 52 0A")))
    }

    @Test
    fun configPacketsMatchTheStockFormat() {
        assertEquals("00 01 84", CaipPackets.hex(CaipPackets.getParam(0x84)))
        assertEquals("10 04 00 AA BB CC", CaipPackets.hex(CaipPackets.setParam(0, byteArrayOf(0xAA.toByte(), 0xBB.toByte(), 0xCC.toByte()))))
    }
}
