package com.luma.features.controlcenter

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan
import com.luma.integrations.android.ControlKind

/**
 * The Control Center's tile glyphs, drawn from simple geometry in a 24 dp viewport.
 *
 * The Material icon set that ships with Compose (`material-icons-core`) has no Wi-Fi,
 * Bluetooth, flashlight, battery-saver or rotation glyph, and the extended set would add
 * tens of megabytes to an APK that is not shrunk. These are not the Material glyphs; they
 * are plain shapes that read at 24 dp and tint like any other vector.
 */
object ControlIcons {

    val Wifi: ImageVector by lazy {
        vector("Wifi") {
            arcTo(Rect(3f, 10f, 21f, 28f), startAngle = 200f, sweepAngle = 140f, forceMoveTo = true)
            arcTo(Rect(6.5f, 13.5f, 17.5f, 24.5f), startAngle = 200f, sweepAngle = 140f, forceMoveTo = true)
            arcTo(Rect(10.4f, 17.4f, 13.6f, 20.6f), startAngle = 0f, sweepAngle = 360f, forceMoveTo = true)
        }
    }

    val Bluetooth: ImageVector by lazy {
        filled("Bluetooth") {
            moveTo(17.71f, 7.71f)
            lineTo(12f, 2f)
            horizontalLineTo(11f)
            verticalLineTo(9.59f)
            lineTo(6.41f, 5f)
            lineTo(5f, 6.41f)
            lineTo(10.59f, 12f)
            lineTo(5f, 17.59f)
            lineTo(6.41f, 19f)
            lineTo(11f, 14.41f)
            verticalLineTo(22f)
            horizontalLineTo(12f)
            lineTo(17.71f, 16.29f)
            lineTo(13.41f, 12f)
            close()
            moveTo(13f, 5.83f)
            lineTo(14.88f, 7.71f)
            lineTo(13f, 9.59f)
            close()
            moveTo(14.88f, 16.29f)
            lineTo(13f, 18.17f)
            verticalLineTo(14.41f)
            close()
        }
    }

    val Airplane: ImageVector by lazy {
        filled("Airplane") {
            moveTo(21f, 16f)
            verticalLineTo(14f)
            lineTo(13f, 9f)
            verticalLineTo(3.5f)
            curveTo(13f, 2.67f, 12.33f, 2f, 11.5f, 2f)
            reflectiveCurveTo(10f, 2.67f, 10f, 3.5f)
            verticalLineTo(9f)
            lineTo(2f, 14f)
            verticalLineTo(16f)
            lineTo(10f, 13.5f)
            verticalLineTo(19f)
            lineTo(8f, 20.5f)
            verticalLineTo(22f)
            lineTo(11.5f, 21f)
            lineTo(15f, 22f)
            verticalLineTo(20.5f)
            lineTo(13f, 19f)
            verticalLineTo(13.5f)
            close()
        }
    }

    /** A torch: trapezoid head, barrel, lens. */
    val Flashlight: ImageVector by lazy {
        filled("Flashlight") {
            moveTo(8f, 2f)
            horizontalLineTo(16f)
            lineTo(15f, 7f)
            horizontalLineTo(9f)
            close()
            moveTo(9f, 8.5f)
            horizontalLineTo(15f)
            verticalLineTo(20f)
            curveTo(15f, 21.1f, 14.1f, 22f, 13f, 22f)
            horizontalLineTo(11f)
            curveTo(9.9f, 22f, 9f, 21.1f, 9f, 20f)
            close()
            moveTo(10.5f, 3.5f)
            horizontalLineTo(13.5f)
            verticalLineTo(5f)
            horizontalLineTo(10.5f)
            close()
        }
    }

    /** A battery with a bolt in it. */
    val BatterySaver: ImageVector by lazy {
        vector("BatterySaver") {
            roundRect(2.5f, 7f, 19.5f, 17f, 2f, 2f)
            moveTo(20.5f, 10.5f)
            horizontalLineTo(22f)
            verticalLineTo(13.5f)
            horizontalLineTo(20.5f)
        }
    }

    /** A phone with a rotation arrow over it. */
    val AutoRotate: ImageVector by lazy {
        vector("AutoRotate") {
            roundRect(8.5f, 6f, 15.5f, 20f, 1.5f, 1.5f)
            arcTo(Rect(3f, 2.5f, 21f, 20.5f), startAngle = 160f, sweepAngle = 150f, forceMoveTo = true)
            moveTo(18.6f, 7.4f)
            lineTo(22.4f, 8.2f)
            lineTo(20.6f, 11.6f)
        }
    }

    /** A circle with a bar: Do Not Disturb. */
    val DoNotDisturb: ImageVector by lazy {
        vector("DoNotDisturb") {
            arcTo(Rect(3.5f, 3.5f, 20.5f, 20.5f), startAngle = 0f, sweepAngle = 360f, forceMoveTo = true)
            moveTo(8f, 12f)
            horizontalLineTo(16f)
        }
    }

    /** A sun: a disc and eight rays. */
    val Brightness: ImageVector by lazy {
        vector("Brightness") {
            arcTo(Rect(8f, 8f, 16f, 16f), startAngle = 0f, sweepAngle = 360f, forceMoveTo = true)
            ray(12f, 2f, 12f, 5f)
            ray(12f, 19f, 12f, 22f)
            ray(2f, 12f, 5f, 12f)
            ray(19f, 12f, 22f, 12f)
            ray(4.9f, 4.9f, 7f, 7f)
            ray(17f, 17f, 19.1f, 19.1f)
            ray(4.9f, 19.1f, 7f, 17f)
            ray(17f, 7f, 19.1f, 4.9f)
        }
    }

    /** The Material "volume up" glyph (speaker + waves). */
    val Volume: ImageVector by lazy {
        filled("Volume") {
            moveTo(3f, 9f)
            verticalLineTo(15f)
            horizontalLineTo(7f)
            lineTo(12f, 20f)
            verticalLineTo(4f)
            lineTo(7f, 9f)
            horizontalLineTo(3f)
            close()
            moveTo(16.5f, 12f)
            curveTo(16.5f, 10.23f, 15.48f, 8.71f, 14f, 7.97f)
            verticalLineTo(16.02f)
            curveTo(15.48f, 15.29f, 16.5f, 13.77f, 16.5f, 12f)
            close()
            moveTo(14f, 3.23f)
            verticalLineTo(5.29f)
            curveTo(16.89f, 6.15f, 19f, 8.83f, 19f, 12f)
            reflectiveCurveTo(16.89f, 17.85f, 14f, 18.71f)
            verticalLineTo(20.77f)
            curveTo(18.01f, 19.86f, 21f, 16.28f, 21f, 12f)
            reflectiveCurveTo(18.01f, 4.14f, 14f, 3.23f)
            close()
        }
    }

    val Expand: ImageVector by lazy {
        filled("Expand") {
            moveTo(16.59f, 8.59f)
            lineTo(12f, 13.17f)
            lineTo(7.41f, 8.59f)
            lineTo(6f, 10f)
            lineTo(12f, 16f)
            lineTo(18f, 10f)
            close()
        }
    }

    val Play: ImageVector by lazy {
        filled("Play") {
            moveTo(8f, 5f)
            verticalLineTo(19f)
            lineTo(19f, 12f)
            close()
        }
    }

    val Pause: ImageVector by lazy {
        filled("Pause") {
            moveTo(7f, 5f)
            horizontalLineTo(10f)
            verticalLineTo(19f)
            horizontalLineTo(7f)
            close()
            moveTo(14f, 5f)
            horizontalLineTo(17f)
            verticalLineTo(19f)
            horizontalLineTo(14f)
            close()
        }
    }

    val Next: ImageVector by lazy {
        filled("Next") {
            moveTo(7f, 5f)
            verticalLineTo(19f)
            lineTo(16f, 12f)
            close()
            moveTo(17f, 5f)
            horizontalLineTo(19f)
            verticalLineTo(19f)
            horizontalLineTo(17f)
            close()
        }
    }

    val Previous: ImageVector by lazy {
        filled("Previous") {
            moveTo(17f, 5f)
            verticalLineTo(19f)
            lineTo(8f, 12f)
            close()
            moveTo(5f, 5f)
            horizontalLineTo(7f)
            verticalLineTo(19f)
            horizontalLineTo(5f)
            close()
        }
    }

    /**
     * A padlock: a filled rounded body (x 5–19, y 10–20, radius 2) and a stroked shackle
     * (x 8–16, up to y 2). Each corner arc starts exactly where the edge before it ends.
     */
    val Lock: ImageVector by lazy {
        ImageVector.Builder(
            name = "Lock",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        )
            .path(
                fill = SolidColor(Color.Black),
                pathBuilder = {
                    moveTo(7f, 10f)
                    horizontalLineTo(17f)
                    arcTo(Rect(15f, 10f, 19f, 14f), startAngle = 270f, sweepAngle = 90f, forceMoveTo = false)
                    verticalLineTo(18f)
                    arcTo(Rect(15f, 16f, 19f, 20f), startAngle = 0f, sweepAngle = 90f, forceMoveTo = false)
                    horizontalLineTo(7f)
                    arcTo(Rect(5f, 16f, 9f, 20f), startAngle = 90f, sweepAngle = 90f, forceMoveTo = false)
                    verticalLineTo(12f)
                    arcTo(Rect(5f, 10f, 9f, 14f), startAngle = 180f, sweepAngle = 90f, forceMoveTo = false)
                    close()
                },
            )
            .path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                pathBuilder = {
                    moveTo(8f, 10f)
                    verticalLineTo(6f)
                    arcTo(Rect(8f, 2f, 16f, 10f), startAngle = 180f, sweepAngle = 180f, forceMoveTo = false)
                    verticalLineTo(10f)
                },
            )
            .build()
    }

    fun forKind(kind: ControlKind): ImageVector = when (kind) {
        ControlKind.WIFI -> Wifi
        ControlKind.BLUETOOTH -> Bluetooth
        ControlKind.AIRPLANE_MODE -> Airplane
        ControlKind.FLASHLIGHT -> Flashlight
        ControlKind.BATTERY_SAVER -> BatterySaver
        ControlKind.AUTO_ROTATE -> AutoRotate
        ControlKind.DO_NOT_DISTURB -> DoNotDisturb
        ControlKind.LOCK_SCREEN -> Lock
    }

    private fun androidx.compose.ui.graphics.vector.PathBuilder.ray(x1: Float, y1: Float, x2: Float, y2: Float) {
        moveTo(x1, y1)
        lineTo(x2, y2)
    }

    /** A stroked, un-filled glyph: `Icon(tint = …)` colours the stroke. */
    /**
     * The arc of the ellipse inscribed in [rect], from [startAngle] sweeping [sweepAngle] degrees
     * clockwise (0° = 3 o'clock, as in `drawArc`). `PathBuilder` only offers SVG-style arcs, so
     * this approximates the arc with cubic Béziers of at most 90° each — well under a hundredth
     * of a unit off at icon size.
     */
    private fun androidx.compose.ui.graphics.vector.PathBuilder.arcTo(rect: Rect, startAngle: Float, sweepAngle: Float, forceMoveTo: Boolean) {
        val cx = rect.left + rect.width / 2.0
        val cy = rect.top + rect.height / 2.0
        val rx = rect.width / 2.0
        val ry = rect.height / 2.0
        val total = if (abs(sweepAngle) >= 360f) 360f else sweepAngle
        val steps = ceil(abs(total) / 90.0).toInt().coerceAtLeast(1)
        val step = Math.toRadians((total / steps).toDouble())
        val k = (4.0 / 3.0) * tan(step / 4)
        fun px(a: Double) = (cx + rx * cos(a)).toFloat()
        fun py(a: Double) = (cy + ry * sin(a)).toFloat()
        var a0 = Math.toRadians(startAngle.toDouble())
        if (forceMoveTo) moveTo(px(a0), py(a0)) else lineTo(px(a0), py(a0))
        repeat(steps) {
            val a1 = a0 + step
            curveTo(
                (cx + rx * (cos(a0) - k * sin(a0))).toFloat(),
                (cy + ry * (sin(a0) + k * cos(a0))).toFloat(),
                (cx + rx * (cos(a1) + k * sin(a1))).toFloat(),
                (cy + ry * (sin(a1) - k * cos(a1))).toFloat(),
                px(a1),
                py(a1),
            )
            a0 = a1
        }
    }

    /** A rounded rectangle outline (SVG-style radii): PathBuilder has no roundRect either. */
    private fun androidx.compose.ui.graphics.vector.PathBuilder.roundRect(left: Float, top: Float, right: Float, bottom: Float, radiusX: Float, radiusY: Float) {
        val rx = radiusX.coerceAtMost((right - left) / 2f)
        val ry = radiusY.coerceAtMost((bottom - top) / 2f)
        moveTo(left + rx, top)
        horizontalLineTo(right - rx)
        arcTo(Rect(right - 2 * rx, top, right, top + 2 * ry), startAngle = 270f, sweepAngle = 90f, forceMoveTo = false)
        verticalLineTo(bottom - ry)
        arcTo(Rect(right - 2 * rx, bottom - 2 * ry, right, bottom), startAngle = 0f, sweepAngle = 90f, forceMoveTo = false)
        horizontalLineTo(left + rx)
        arcTo(Rect(left, bottom - 2 * ry, left + 2 * rx, bottom), startAngle = 90f, sweepAngle = 90f, forceMoveTo = false)
        verticalLineTo(top + ry)
        arcTo(Rect(left, top, left + 2 * rx, top + 2 * ry), startAngle = 180f, sweepAngle = 90f, forceMoveTo = false)
        close()
    }

    private fun vector(name: String, block: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathFillType = PathFillType.NonZero,
            pathBuilder = block,
        ).build()

    private fun filled(name: String, block: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).path(fill = SolidColor(Color.Black), pathBuilder = block).build()
}
