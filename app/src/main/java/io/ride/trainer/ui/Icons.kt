package io.ride.trainer.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** Small hand-drawn icons on a 24×24 grid. Drawn in black; tint them with `Icon(tint = …)`. */
object RideIcons {
    val Bike: ImageVector by lazy {
        ImageVector.Builder("Bike", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Wheels, centred on (6,16) and (18,16).
                moveTo(2f, 16f)
                arcToRelative(4f, 4f, 0f, true, true, 8f, 0f)
                arcToRelative(4f, 4f, 0f, true, true, -8f, 0f)
                close()
                moveTo(14f, 16f)
                arcToRelative(4f, 4f, 0f, true, true, 8f, 0f)
                arcToRelative(4f, 4f, 0f, true, true, -8f, 0f)
                close()
                // Frame: rear hub, bottom bracket, seat tube top, head tube, front hub.
                moveTo(6f, 16f)
                lineTo(12f, 16f)
                lineTo(16f, 9f)
                lineTo(18f, 16f)
                moveTo(6f, 16f)
                lineTo(10f, 9f)
                lineTo(12f, 16f)
                moveTo(10f, 9f)
                lineTo(16f, 9f)
                // Saddle and handlebar.
                moveTo(8.5f, 7f)
                lineTo(11.5f, 7f)
                moveTo(10f, 7f)
                lineTo(10f, 9f)
                moveTo(16f, 9f)
                lineTo(15f, 6f)
                lineTo(17.5f, 6f)
            }
        }.build()
    }

    val Heart: ImageVector by lazy {
        ImageVector.Builder("Heart", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 21f)
                curveTo(5f, 15.5f, 2f, 12f, 2f, 8.5f)
                curveTo(2f, 5.5f, 4.5f, 3f, 7.5f, 3f)
                curveTo(9.5f, 3f, 11f, 4f, 12f, 5.5f)
                curveTo(13f, 4f, 14.5f, 3f, 16.5f, 3f)
                curveTo(19.5f, 3f, 22f, 5.5f, 22f, 8.5f)
                curveTo(22f, 12f, 19f, 15.5f, 12f, 21f)
                close()
            }
        }.build()
    }

    /** LOOK-12: the Heart outline, for the Devices toggle. */
    val HeartOutline: ImageVector by lazy {
        ImageVector.Builder("HeartOutline", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 20f)
                curveTo(5.5f, 15f, 3f, 11.8f, 3f, 8.7f)
                curveTo(3f, 6.1f, 5f, 4f, 7.6f, 4f)
                curveTo(9.4f, 4f, 11f, 5f, 12f, 6.6f)
                curveTo(13f, 5f, 14.6f, 4f, 16.4f, 4f)
                curveTo(19f, 4f, 21f, 6.1f, 21f, 8.7f)
                curveTo(21f, 11.8f, 18.5f, 15f, 12f, 20f)
                close()
            }
        }.build()
    }

    /** LOOK-12: the Bluetooth rune, beside a device's connection status. */
    val Bluetooth: ImageVector by lazy {
        ImageVector.Builder("Bluetooth", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6.5f, 7f)
                lineTo(17f, 16.5f)
                lineTo(12f, 21f)
                lineTo(12f, 3f)
                lineTo(17f, 7.5f)
                lineTo(6.5f, 17f)
            }
        }.build()
    }
}
