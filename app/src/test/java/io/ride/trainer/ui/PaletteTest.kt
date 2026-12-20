package io.ride.trainer.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PaletteTest {

    private fun contrast(a: Color, b: Color): Float {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05f) / (lo + 0.05f)
    }

    private fun assertContrast(fg: Color, bg: Color, min: Float, what: String) {
        val ratio = contrast(fg, bg)
        assertTrue("$what: contrast $ratio < $min", ratio >= min)
    }

    @Test // LOOK-6
    fun textIsReadableOnEverySurface() {
        Palette.surfaces.forEachIndexed { i, bg ->
            assertContrast(Palette.text, bg, 4.5f, "text on surface $i")
            assertContrast(Palette.mutedText, bg, 4.5f, "muted text on surface $i")
        }
    }

    @Test // LOOK-6
    fun accentAndSeriesStandOutOnCards() {
        assertContrast(Palette.accent, Palette.card, 3f, "accent on card")
        with(Charts) {
            listOf(power, cadence, resistance, heartRate, grass).forEach { assertContrast(it, Palette.card, 3f, "series $it on card") }
        }
        assertContrast(Palette.onAccent, Palette.accent, 3f, "on-accent on accent")
        assertContrast(Palette.onAccent, Palette.tonal, 3f, "on-accent on tonal")
    }

    @Test // LOOK-14
    fun zoneColorsStandOutOnCards() {
        assertEquals(5, ZoneColors.all.size)
        ZoneColors.all.forEach { assertContrast(it, Palette.card, 3f, "zone $it on card") }
        assertEquals(Palette.line, ZoneColors.of(null))
    }

    @Test // LOOK-4
    fun stateColorsDifferFromAccent() {
        listOf(TargetColors.good, TargetColors.near, TargetColors.off).forEach { assertNotEquals(Palette.accent, it) }
    }

    @Test // LOOK-1, LOOK-3
    fun colorSchemeMapsRoles() {
        val s = RideColorScheme
        assertEquals(Palette.background, s.background)
        assertEquals(Palette.background, s.surface)
        assertEquals(Palette.card, s.surfaceContainer) // chart panels
        assertEquals(Palette.card, s.surfaceContainerHighest) // filled Card
        assertEquals(Palette.raised, s.surfaceContainerHigh) // dialogs, stat tiles, "Next"
        assertEquals(Palette.accent, s.primary)
        assertEquals(Palette.onAccent, s.onPrimary)
        assertEquals(Palette.tonal, s.secondaryContainer)
        assertEquals(Palette.onAccent, s.onSecondaryContainer)
        assertEquals(Palette.text, s.onSurface)
        assertEquals(Palette.mutedText, s.onSurfaceVariant)
        assertEquals(Palette.outline, s.outline)
        assertEquals(Palette.line, s.outlineVariant)
        assertEquals(Palette.error, s.error)
    }
}
