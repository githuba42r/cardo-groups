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
}
