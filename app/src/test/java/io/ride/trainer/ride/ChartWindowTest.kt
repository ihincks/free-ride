package io.ride.trainer.ride

import org.junit.Assert.assertEquals
import org.junit.Test

/** The charts' zoomable, rolling time window. See specs/05-ride.md, RIDE-25 to RIDE-27. */
class ChartWindowTest {

    private fun assertWindow(start: Float, span: Float, w: ChartWindow) {
        assertEquals("start", start, w.startSec, 0.01f)
        assertEquals("span", span, w.spanSec, 0.01f)
    }

    @Test // RIDE-26
    fun following_putsPositionThreeQuartersAcross() {
        assertWindow(1200f - 450f, 600f, ChartWindow.following(1200f, 2700f))
    }

    @Test // RIDE-26
    fun following_stopsAtTheAxisEnds() {
        assertWindow(0f, 600f, ChartWindow.following(60f, 2700f))
        assertWindow(2100f, 600f, ChartWindow.following(2650f, 2700f))
    }

    @Test // RIDE-26
    fun following_shortAxis_showsWholeAxis() {
        assertWindow(0f, 300f, ChartWindow.following(100f, 300f))
        assertWindow(0f, 600f, ChartWindow.following(100f, 600f))
    }

    @Test // RIDE-26
    fun following_freeRide_latestSampleAtRightEdge() {
        // A free ride's axis is the elapsed time once past 10 minutes (RIDE-19).
        val w = ChartWindow.following(900f, 900f)
        assertWindow(300f, 600f, w)
        assertEquals(1f, w.fraction(900f), 0.001f)
    }

    @Test // RIDE-25
    fun zoom_keepsFocusPointInPlace() {
        val w = ChartWindow(600f, 600f).zoomed(2f, 0.25f, 2700f)
        assertWindow(675f, 300f, w)
        assertEquals(0.25f, w.fraction(750f), 0.001f)
    }

    @Test // RIDE-25
    fun zoom_limitedToOneMinuteAndWholeAxis() {
        assertWindow(600f, 60f, ChartWindow(600f, 120f).zoomed(10f, 0f, 2700f))
        assertWindow(0f, 2700f, ChartWindow(600f, 600f).zoomed(0.01f, 0.5f, 2700f))
    }

    @Test // RIDE-25
    fun zoom_nearAnEnd_staysInsideAxis() {
        assertWindow(1500f, 1200f, ChartWindow(2100f, 600f).zoomed(0.5f, 0.9f, 2700f))
    }

    @Test // RIDE-25
    fun pan_movesByFractionOfWidth_andStopsAtEnds() {
        assertWindow(750f, 600f, ChartWindow(600f, 600f).panned(0.25f, 2700f))
        assertWindow(0f, 600f, ChartWindow(100f, 600f).panned(-1f, 2700f))
        assertWindow(2100f, 600f, ChartWindow(2000f, 600f).panned(1f, 2700f))
    }

    @Test // RIDE-27
    fun centredOn_movesWindowAroundTouch() {
        assertWindow(1000f, 600f, ChartWindow(0f, 600f).centredOn(1300f, 2700f))
        assertWindow(0f, 600f, ChartWindow(1000f, 600f).centredOn(10f, 2700f))
    }

    @Test // RIDE-25
    fun axisShorterThanOneMinute_showsWholeAxis() {
        assertWindow(0f, 30f, ChartWindow(0f, 30f).zoomed(4f, 0.5f, 30f))
    }
}
