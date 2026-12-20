package io.ride.trainer.ride

import kotlin.math.max
import kotlin.math.min

/** RIDE-26: how wide the window is while following a ride. */
const val FOLLOW_SPAN_SEC = 600f

/** RIDE-26: how far across the window the current position sits while following. */
const val FOLLOW_AT = 0.75f

/** RIDE-25: the narrowest the window can be zoomed to. */
const val MIN_SPAN_SEC = 60f

/** RIDE-26: how long after the last touch the window goes back to following. */
const val REFOLLOW_MS = 10_000L

/** The part of the time axis (RIDE-19) the charts show: [startSec] to [startSec] + [spanSec]. */
data class ChartWindow(val startSec: Float, val spanSec: Float) {
    val endSec: Float get() = startSec + spanSec

    /** Where [sec] falls across the window: 0 at its start, 1 at its end. */
    fun fraction(sec: Float): Float = (sec - startSec) / spanSec

    /** The time at [fraction] across the window. */
    fun at(fraction: Float): Float = startSec + fraction * spanSec

    /** RIDE-25: kept between [MIN_SPAN_SEC] and the whole axis, and inside it. */
    fun clamped(axisEndSec: Float): ChartWindow {
        val axis = max(axisEndSec, 1f)
        val span = spanSec.coerceIn(min(MIN_SPAN_SEC, axis), axis)
        return ChartWindow(startSec.coerceIn(0f, axis - span), span)
    }

    /**
     * RIDE-25: zoomed by [factor] (above 1 zooms in) around the point [focus] of the way across,
     * which stays where it is on screen.
     */
    fun zoomed(factor: Float, focus: Float, axisEndSec: Float): ChartWindow {
        val axis = max(axisEndSec, 1f)
        val span = (spanSec / factor).coerceIn(min(MIN_SPAN_SEC, axis), axis)
        val pivot = at(focus)
        return ChartWindow(pivot - focus * span, span).clamped(axisEndSec)
    }

    /** RIDE-25: moved by [fraction] of its width (positive is later in the ride). */
    fun panned(fraction: Float, axisEndSec: Float): ChartWindow =
        copy(startSec = startSec + fraction * spanSec).clamped(axisEndSec)

    /** RIDE-27: the same width, centred on [sec]. */
    fun centredOn(sec: Float, axisEndSec: Float): ChartWindow =
        copy(startSec = sec - spanSec / 2).clamped(axisEndSec)

    companion object {
        /** The whole axis (RIDE-19). */
        fun whole(axisEndSec: Float) = ChartWindow(0f, max(axisEndSec, 1f))

        /** RIDE-26: 10 minutes with [positionSec] three quarters across, stopping at the axis's ends. */
        fun following(positionSec: Float, axisEndSec: Float): ChartWindow =
            ChartWindow(positionSec - FOLLOW_AT * FOLLOW_SPAN_SEC, FOLLOW_SPAN_SEC).clamped(axisEndSec)
    }
}
