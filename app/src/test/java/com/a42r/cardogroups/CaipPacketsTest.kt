package com.a42r.cardogroups

import org.junit.Assert.assertEquals
import org.junit.Test

class CaipPacketsTest {
    @Test fun startGroupIsGroupingStartMaster() = assertEquals("30 21 01 00", CaipPackets.hex(CaipPackets.startGroup))
    @Test fun joinGroupIsGroupingStartMember() = assertEquals("30 21 00 00", CaipPackets.hex(CaipPackets.joinGroup))
    @Test fun addRidersIsGroupingAddRiders() = assertEquals("30 21 04 00", CaipPackets.hex(CaipPackets.addRiders))
    @Test fun cancelIsGroupingClose() = assertEquals("30 21 03 00", CaipPackets.hex(CaipPackets.cancelGrouping))
}
