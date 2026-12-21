package io.ride.trainer.ride

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkHoldTest {

    @Test // BIKE-16
    fun foregroundAlwaysHolds() {
        RideStatus.entries.forEach { assertTrue(holdLinks(foreground = true, status = it)) }
    }

    @Test // BIKE-16
    fun backgroundHoldsOnlyDuringARide() {
        assertTrue(holdLinks(foreground = false, status = RideStatus.Running))
        assertTrue(holdLinks(foreground = false, status = RideStatus.Paused))
        assertFalse(holdLinks(foreground = false, status = RideStatus.Idle))
        assertFalse(holdLinks(foreground = false, status = RideStatus.Finished))
    }
}
