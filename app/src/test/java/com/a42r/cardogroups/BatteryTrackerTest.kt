package com.a42r.cardogroups

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BatteryTrackerTest {
    @Test
    fun notChargingIsShownAsReported() {
        assertEquals(Battery(63, false), BatteryTracker().onReport(0, Battery(63, false)))
    }

    @Test
    fun chargingAnimationShowsThePeak() {
        val t = BatteryTracker()
        assertNull(t.onReport(0, Battery(0, true)))
        assertEquals(Battery(50, true), t.onReport(1_000, Battery(50, true)))
        assertEquals(Battery(100, true), t.onReport(2_000, Battery(100, true)))
        assertEquals(Battery(100, true), t.onReport(3_000, Battery(0, true)))
        assertEquals(Battery(100, true), t.onReport(4_000, Battery(25, true)))
    }

    @Test
    fun oldPeaksAgeOut() {
        val t = BatteryTracker(windowMs = 6_000)
        t.onReport(0, Battery(100, true))
        assertEquals(Battery(40, true), t.onReport(10_000, Battery(40, true)))
    }

    @Test
    fun aSteadyZeroWhileChargingIsEventuallyShown() {
        val t = BatteryTracker()
        assertNull(t.onReport(0, Battery(0, true)))
        assertEquals(Battery(0, true), t.onReport(3_500, Battery(0, true)))
    }

    @Test
    fun unpluggingGoesBackToPlainReports() {
        val t = BatteryTracker()
        t.onReport(0, Battery(100, true))
        assertEquals(Battery(80, false), t.onReport(1_000, Battery(80, false)))
    }
}
