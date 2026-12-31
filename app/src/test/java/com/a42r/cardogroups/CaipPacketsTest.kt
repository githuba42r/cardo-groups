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

    @Test
    fun muteAndMicPackets() {
        assertEquals("C4 01", CaipPackets.hex(CaipPackets.micMute(true)))
        assertEquals("C4 00", CaipPackets.hex(CaipPackets.micMute(false)))
        assertEquals("30 22 01 01 01", CaipPackets.hex(CaipPackets.groupMute(true)))
        assertEquals("30 22 01 01 00", CaipPackets.hex(CaipPackets.groupMute(false)))
        assertEquals(true, CaipDecoder.micMuted(byteArrayOf(0x51, 0x64, 0xC4.toByte(), 1)))
        assertEquals(false, CaipDecoder.micMuted(byteArrayOf(0xC4.toByte(), 0)))
        assertEquals(null, CaipDecoder.micMuted(byteArrayOf(0x51, 0x64)))
    }

    @Test
    fun mediaSource() {
        val idle = CaipDecoder.mediaSource(byteArrayOf(0x50, 1, 0, 0, 0x22, 0x2E, 0))!!
        assertEquals(false, idle.isRadio)
        val radio = CaipDecoder.mediaSource(byteArrayOf(0x50, 5, 0, 0x11, 0x22, 0x2E, 0))!!
        assertEquals(true, radio.isRadio)
        // Seen after "radio off": stand-by with a lingering radio nibble is not the radio.
        assertEquals(false, CaipDecoder.mediaSource(byteArrayOf(0x50, 1, 0, 0x10, 0x22, 0x2E, 0))!!.isRadio)
        assertEquals(false, CaipDecoder.mediaSource(byteArrayOf(0x50, 4, 0, 0, 0, 0, 0))!!.isRadio)
        assertEquals("30 20 01 00", CaipPackets.hex(CaipPackets.radioOff))
        assertEquals("30 23 70 00", CaipPackets.hex(CaipPackets.mediaRadioToggle))
    }
}
