package com.luma.core.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Luma OS's default backdrop: a procedural "aurora" mesh gradient.
 *
 * Generated in code rather than shipped as a bitmap, which means:
 *  - zero APK weight and no asset to license;
 *  - it adapts to any screen size without cropping;
 *  - it costs nothing at idle — there is no animation, so nothing invalidates and the
 *    surface is never re-rendered while the user is not interacting.
 *
 * It also makes a good test subject for the glass renderer: the soft colour transitions
 * are exactly what reveals whether a backdrop blur is really sampling what is behind it.
 */
@Composable
fun AuroraBackdrop(
    modifier: Modifier = Modifier,
    darkTheme: Boolean = true,
    seed: Color = LumaPalette.Accent,
) {
    Box(modifier.background(if (darkTheme) LumaPalette.Ink else LumaPalette.Paper)) {
        Canvas(Modifier.fillMaxSize()) {
            val width = size.width
            val height = size.height

            fun radial(center: Offset, radius: Float, color: Color, alpha: Float) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(color.copy(alpha = alpha), color.copy(alpha = 0f)),
                        center = center,
                        radius = radius,
                    ),
                )
            }

            if (darkTheme) {
                radial(Offset(width * 0.12f, height * 0.08f), width * 0.95f, seed, 0.55f)
                radial(Offset(width * 0.92f, height * 0.22f), width * 0.75f, Color(0xFF7A5CFF), 0.42f)
                radial(Offset(width * 0.30f, height * 0.95f), width * 1.05f, Color(0xFF1FB6A6), 0.34f)
                radial(Offset(width * 0.85f, height * 0.85f), width * 0.65f, Color(0xFFFF7A59), 0.20f)
            } else {
                radial(Offset(width * 0.15f, height * 0.10f), width * 0.95f, seed, 0.30f)
                radial(Offset(width * 0.90f, height * 0.25f), width * 0.75f, Color(0xFFB9A6FF), 0.35f)
                radial(Offset(width * 0.35f, height * 0.95f), width * 1.0f, Color(0xFF8FE3D9), 0.30f)
                radial(Offset(width * 0.85f, height * 0.80f), width * 0.6f, Color(0xFFFFC2A8), 0.22f)
            }
        }
    }
}
