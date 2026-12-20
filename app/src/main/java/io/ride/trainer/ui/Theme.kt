package io.ride.trainer.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** LOOK-3: the palette's named roles. Screens get most of these through [MaterialTheme.colorScheme]. */
object Palette {
    val background = Color(0xFF0B1B18)
    val card = Color(0xFF172722)
    val cardEdge = Color(0xFF24352F)
    val raised = Color(0xFF2A3833)
    val line = Color(0xFF38453D)
    val outline = Color(0xFF7F9488)
    val accent = Color(0xFF679A36)
    val accentBright = Color(0xFF9DDF4E)
    val tonal = Color(0xFF41612A)
    val onAccent = Color(0xFFFFFFFF)
    val text = Color(0xFFF3F5F1)
    val mutedText = Color(0xFFB5C0B8)
    val error = Color(0xFFFF5252)

    /** Surfaces that text must stay readable on (LOOK-6). */
    val surfaces = listOf(background, card, raised)
}

/** LOOK-4: colors for "on target", "close", "off target", also used for device status. */
object TargetColors {
    val good = Color(0xFF8AD341)
    val near = Color(0xFFFFC107)
    val off = Color(0xFFFF5252)
}

/** LOOK-14: one colour per effort zone, cool to warm. */
object ZoneColors {
    val all = listOf(Color(0xFF8FA9B8), Color(0xFF5FB0A0), Color(0xFFD9C84A), Color(0xFFF08A3C), Color(0xFFE8505B))

    /** [zone] 1–5's colour, or Line for no zone. */
    fun of(zone: Int?): Color = zone?.let { all.getOrNull(it - 1) } ?: Palette.line
}

/**
 * LOOK-1, LOOK-3: the one, always-dark color scheme. Material components pick their colors from these
 * slots: Scaffold and Surface use background/surface; filled cards use surfaceContainerHighest and chart
 * panels surfaceContainer (both Card); dialogs and stat tiles use surfaceContainerHigh (Raised); tonal
 * buttons and the selected half of a segmented toggle use secondaryContainer (Tonal); outlined buttons
 * use outline, dividers outlineVariant (Line).
 */
val RideColorScheme = darkColorScheme(
    primary = Palette.accent,
    onPrimary = Palette.onAccent,
    primaryContainer = Palette.tonal,
    onPrimaryContainer = Palette.onAccent,
    inversePrimary = Palette.accentBright,
    secondary = Palette.accent,
    onSecondary = Palette.onAccent,
    secondaryContainer = Palette.tonal,
    onSecondaryContainer = Palette.onAccent,
    tertiary = Palette.accent,
    onTertiary = Palette.onAccent,
    tertiaryContainer = Palette.tonal,
    onTertiaryContainer = Palette.onAccent,
    background = Palette.background,
    onBackground = Palette.text,
    surface = Palette.background,
    onSurface = Palette.text,
    surfaceVariant = Palette.card,
    onSurfaceVariant = Palette.mutedText,
    surfaceTint = Palette.background, // no tint on elevated surfaces
    surfaceBright = Palette.raised,
    surfaceDim = Palette.background,
    surfaceContainerLowest = Palette.background,
    surfaceContainerLow = Palette.card,
    surfaceContainer = Palette.card,
    surfaceContainerHigh = Palette.raised,
    surfaceContainerHighest = Palette.card,
    inverseSurface = Palette.text,
    inverseOnSurface = Palette.background,
    outline = Palette.outline,
    outlineVariant = Palette.line,
    error = Palette.error,
    onError = Palette.background,
    errorContainer = Color(0xFF4D1A1A),
    onErrorContainer = Palette.text,
    scrim = Color.Black,
)

/** LOOK-8: chart panels and the "Next" strip. */
val PanelShape = RoundedCornerShape(12.dp)

/** LOOK-7, LOOK-8: buttons keep Material's full (pill) shape; cards use 16 dp corners. */
private val RideShapes = Shapes(medium = RoundedCornerShape(16.dp))

/** LOOK-8: the 1 dp edge round cards and panels. */
val CardEdge = BorderStroke(1.dp, Palette.cardEdge)

@Composable
fun RideTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = RideColorScheme, shapes = RideShapes, content = content)
}

/** LOOK-8: a filled card with a thin edge and no shadow. */
@Composable
fun RideCard(
    modifier: Modifier = Modifier,
    colors: CardColors = CardDefaults.cardColors(),
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(modifier = modifier, colors = colors, border = CardEdge, content = content)
}

/**
 * A dialog button in the normal text color (LOOK-7). The accent, which TextButton uses by default,
 * is hard to read on the dialog's Raised background.
 */
@Composable
fun DialogButton(text: String, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
    ) { Text(text, fontWeight = FontWeight.SemiBold) }
}
