package io.ride.trainer.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * One layer of the skyline, back to front. [base] is where the ridge sits, as a fraction of the height;
 * [amp] and [period] shape its hills, in dp so the skyline keeps its look on any width. A layer with
 * [treeMax] has a line of pines along its ridge.
 */
private class Layer(
    val base: Float,
    val amp: Float,
    val period: Float,
    val color: Color,
    val seed: Int,
    val treeMax: Float? = null,
    val mist: Float = 0f,
)

/** LOOK-11: lighter and hazier with distance; pines on the two nearest layers. */
private val Layers = listOf(
    Layer(base = 0.42f, amp = 16f, period = 190f, color = Color(0xFF2E4A39), seed = 11, mist = 0.07f),
    Layer(base = 0.55f, amp = 12f, period = 140f, color = Color(0xFF223A2D), seed = 23, mist = 0.05f),
    Layer(base = 0.68f, amp = 7f, period = 110f, color = Color(0xFF172C22), seed = 37, treeMax = 11f, mist = 0.03f),
    Layer(base = 0.82f, amp = 5f, period = 90f, color = Color(0xFF0F211B), seed = 41, treeMax = 18f),
)

private val SkyTop = Color(0xFF2B4535)
private val SkyMid = Color(0xFF1C3127)

/** LOOK-11: the misty mountain and pine skyline. Deterministic: the same size always draws the same picture. */
@Composable
fun ForestBackdrop(modifier: Modifier = Modifier) {
    Spacer(modifier.drawWithCache {
        val w = size.width
        val h = size.height
        val px = density
        val shapes = Layers.map { layer ->
            val rnd = Random(layer.seed)
            val phases = FloatArray(3) { rnd.nextFloat() * 2 * PI.toFloat() }
            val period = layer.period * px
            fun ridgeY(x: Float): Float {
                val t = 2 * PI.toFloat() * x / period
                val v = 0.55f * sin(t + phases[0]) + 0.3f * sin(t * 2.13f + phases[1]) + 0.15f * sin(t * 4.7f + phases[2])
                return layer.base * h - layer.amp * px * v
            }
            val path = Path().apply {
                moveTo(0f, h)
                var x = 0f
                val step = 3f * px
                while (x <= w + step) {
                    lineTo(x, ridgeY(x))
                    x += step
                }
                lineTo(w, h)
                close()
            }
            layer.treeMax?.let { max ->
                var x = -4f * px
                while (x < w + 8f * px) {
                    val tree = (0.45f + 0.55f * rnd.nextFloat()) * max * px
                    val half = tree * 0.27f
                    val foot = ridgeY(x) + 2f * px
                    path.moveTo(x - half, foot)
                    path.lineTo(x, foot - tree)
                    path.lineTo(x + half, foot)
                    path.close()
                    x += (2.5f + 4f * rnd.nextFloat()) * px
                }
            }
            layer to path
        }
        val sky = Brush.verticalGradient(0f to SkyTop, 0.5f to SkyMid, 1f to Palette.background)
        val fade = Brush.verticalGradient(0.7f to Color.Transparent, 1f to Palette.background, startY = 0f, endY = h)

        onDrawBehind {
            drawRect(sky)
            shapes.forEach { (layer, path) ->
                drawPath(path, layer.color)
                if (layer.mist > 0f) {
                    // A band of haze just below this ridge, in front of it, so the next layer rises out of mist.
                    val top = layer.base * h
                    drawRect(
                        Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = 0f), Color.White.copy(alpha = layer.mist), Color.White.copy(alpha = 0f)),
                            startY = top - 6f * px, endY = top + 14f * px,
                        ),
                        topLeft = Offset(0f, top - 6f * px),
                        size = Size(w, 20f * px),
                    )
                }
            }
            drawRect(fade)
        }
    })
}

/**
 * LOOK-11: a header that draws the skyline behind the status bar and [content]. [skyline] is extra room
 * above [content] so the mountains show.
 */
@Composable
fun ForestHeader(modifier: Modifier = Modifier, skyline: Dp = 32.dp, content: @Composable () -> Unit) {
    Box(modifier.fillMaxWidth()) {
        ForestBackdrop(Modifier.matchParentSize())
        Column(Modifier.statusBarsPadding()) {
            Spacer(Modifier.height(skyline))
            content()
        }
    }
}
