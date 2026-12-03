package com.luma.core.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.luma.core.design.LumaPalette

/**
 * Luma OS theme.
 *
 * Material 3 is used for the colour/typography scaffolding (so text, sliders and switches
 * behave correctly) but every *surface* is drawn by the Glass Engine — Luma never shows a
 * stock elevated Material surface.
 *
 * Dynamic colour follows the system wallpaper on Android 12+, and falls back to the
 * curated Luma palette below that. The dynamic tint is also what the glass material
 * blends into its own tint, so the whole system shifts together.
 */
@Composable
fun LumaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = LumaTypography,
        content = content,
    )
}

private val DarkColorScheme = darkColorScheme(
    primary = LumaPalette.Accent,
    onPrimary = Color.White,
    primaryContainer = LumaPalette.Accent.copy(alpha = 0.28f),
    onPrimaryContainer = LumaPalette.OnInk,
    secondary = LumaPalette.AccentSoft,
    onSecondary = LumaPalette.Ink,
    tertiary = LumaPalette.Success,
    background = LumaPalette.Ink,
    onBackground = LumaPalette.OnInk,
    surface = LumaPalette.InkElevated,
    onSurface = LumaPalette.OnInk,
    surfaceVariant = LumaPalette.InkElevated,
    onSurfaceVariant = LumaPalette.OnInkMuted,
    error = LumaPalette.Danger,
    onError = Color.White,
    outline = LumaPalette.OnInkMuted.copy(alpha = 0.35f),
)

private val LightColorScheme = lightColorScheme(
    primary = LumaPalette.Accent,
    onPrimary = Color.White,
    primaryContainer = LumaPalette.Accent.copy(alpha = 0.18f),
    onPrimaryContainer = LumaPalette.OnPaper,
    secondary = LumaPalette.Accent,
    onSecondary = Color.White,
    tertiary = LumaPalette.Success,
    background = LumaPalette.Paper,
    onBackground = LumaPalette.OnPaper,
    surface = LumaPalette.PaperElevated,
    onSurface = LumaPalette.OnPaper,
    surfaceVariant = LumaPalette.Paper,
    onSurfaceVariant = LumaPalette.OnPaperMuted,
    error = LumaPalette.Danger,
    onError = Color.White,
    outline = LumaPalette.OnPaperMuted.copy(alpha = 0.35f),
)

/**
 * Type scale. Slightly tighter than the Material default so glass surfaces stay compact
 * and dense with information without looking cramped.
 */
val LumaTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 14.sp,
    ),
)
