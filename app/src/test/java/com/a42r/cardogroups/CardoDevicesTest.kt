package com.a42r.cardogroups

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CardoDevicesTest {
    @Test fun matchesCardoPrefixes() {
        assertTrue(CardoDevices.isCardoAddress("00:0A:9B:12:34:56"))
        assertTrue(CardoDevices.isCardoAddress("00:02:5B:AA:BB:CC"))
        assertTrue(CardoDevices.isCardoAddress("f8:23:87:00:00:01"))
    }

    @Test fun rejectsOtherVendors() {
        assertFalse(CardoDevices.isCardoAddress("AA:BB:CC:DD:EE:FF"))
        assertFalse(CardoDevices.isCardoAddress(null))
    }
}
