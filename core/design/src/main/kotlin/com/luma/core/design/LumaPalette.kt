package com.luma.core.design

import androidx.compose.ui.graphics.Color

/**
 * The Luma OS palette.
 *
 * Two anchor colours only: a deep ink for dark surfaces and a paper white for light
 * surfaces. Everything else is derived at runtime from the dynamic tint, which is
 * what keeps glass legible over arbitrary wallpapers.
 *
 * No colour here is a "brand gradient" applied blindly — glass materials stay close
 * to neutral so content contrast survives.
 */
object LumaPalette {

    val Ink = Color(0xFF0B0D12)
    val InkElevated = Color(0xFF161922)
    val Paper = Color(0xFFF7F8FA)
    val PaperElevated = Color(0xFFFFFFFF)

    val OnInk = Color(0xFFF2F4F8)
    val OnInkMuted = Color(0xFFA6ADBD)
    val OnPaper = Color(0xFF14161C)
    val OnPaperMuted = Color(0xFF5A6273)

    val Accent = Color(0xFF4C8DFF)
    val AccentSoft = Color(0xFF8FB8FF)
    val Success = Color(0xFF37C978)
    val Warning = Color(0xFFF5A524)
    val Danger = Color(0xFFFF5C5C)

    /** Specular highlight colour; always white, only its alpha varies. */
    val Highlight = Color(0xFFFFFFFF)

    fun scrim(darkTheme: Boolean): Color = if (darkTheme) Ink else Paper

    fun onSurface(darkTheme: Boolean): Color = if (darkTheme) OnInk else OnPaper

    fun onSurfaceMuted(darkTheme: Boolean): Color = if (darkTheme) OnInkMuted else OnPaperMuted

    /** Default glass tint when no dynamic tint is available. */
    fun glassTint(darkTheme: Boolean): Color = if (darkTheme) Color(0xFF1A1E28) else Color(0xFFE9ECF3)
}
