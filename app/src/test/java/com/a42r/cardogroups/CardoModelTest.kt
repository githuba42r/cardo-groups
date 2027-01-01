package com.a42r.cardogroups

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CardoModelTest {
    @Test
    fun parsesFactoryNames() {
        assertEquals("PT Edge", CardoModel.parse("PT EDGE"))
        assertEquals("PT Slim", CardoModel.parse("PT SLIM"))
        assertEquals("PT Bold", CardoModel.parse("PACKTALK BOLD"))
        assertEquals("Freecom 4X", CardoModel.parse("FREECOM 4x"))
    }

    @Test
    fun ignoresOtherNames() {
        assertNull(CardoModel.parse("PhilG"))
        assertNull(CardoModel.parse(null))
        assertNull(CardoModel.parse("E6-286406AA"))
    }

    @Test
    fun titleShowsModelAndName() {
        assertEquals("PT Edge: PhilG", CardoModel.title("PT Edge", "PhilG"))
        assertEquals("PT Slim: Dave", CardoModel.title("PT Slim", "Dave"))
        assertEquals("PT Edge", CardoModel.title("PT Edge", "PT EDGE"))
        assertEquals("PhilG", CardoModel.title(null, "PhilG"))
        assertEquals(null, CardoModel.title(null, null))
    }

    @Test
    fun modelFromSerial() {
        assertEquals("PT Edge", CardoModel.fromSerial("PT12345678"))
        assertEquals(null, CardoModel.fromSerial("ZZ1"))
        assertEquals(null, CardoModel.fromSerial(null))
    }

    @Test
    fun serialFrame() {
        val frame = byteArrayOf(0x43, 4, 'P'.code.toByte(), 'T'.code.toByte(), '1'.code.toByte(), '2'.code.toByte(), 1, 2, 3, 4, 5, 6)
        assertEquals("PT12", CaipDecoder.serialNumber(frame))
    }

    @Test fun identifiesCardoDevicesForThePicker() {
        assertEquals("PT Edge", CardoModel.identify("PT Edge", "PhilG", false)?.model)
        assertEquals("PT Edge", CardoModel.identify(null, "PT EDGE", false)?.model)
        assertEquals(null, CardoModel.identify(null, "PhilG", true)?.model)
        assertEquals(true, CardoModel.identify(null, "PhilG", true) != null)
        assertEquals(null, CardoModel.identify(null, "Galaxy Watch", false))
    }
}
