package com.luma.features.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.luma.core.device.DeviceCapabilities
import com.luma.core.glass.GlassButton
import com.luma.core.glass.GlassCard
import com.luma.core.glass.GlassIconContainer
import com.luma.core.glass.GlassSurface
import com.luma.core.glass.LocalGlassMaterial
import com.luma.core.glass.capabilities.GlassCapabilities
import com.luma.core.glass.capabilities.RenderingProfile
import com.luma.core.glass.capabilities.RenderingProfileRecommender
import com.luma.core.design.LumaSpacing

/**
 * First-run flow.
 *
 * Three pages: what Luma is, what this device can honestly do, and what Luma will and
 * will not ask for. Nothing is requested during onboarding — permissions are asked for
 * later, in context, from the screen that needs them.
 *
 * The whole screen renders on the caller's `GlassScene`, so the very first thing a new
 * user sees is the real material at the profile their device will actually use.
 */
@Composable
fun OnboardingScreen(
    device: DeviceCapabilities,
    capabilities: GlassCapabilities,
    recommendedProfile: RenderingProfile,
    onComplete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var page by remember { mutableIntStateOf(0) }
    val material = LocalGlassMaterial.current

    Column(
        modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = LumaSpacing.xl, vertical = LumaSpacing.xl),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(LumaSpacing.xxl))

        when (page) {
            0 -> WelcomePage()
            1 -> DevicePage(
                device = device,
                capabilities = capabilities,
                recommendedProfile = recommendedProfile,
            )
            else -> ControlPage()
        }

        Spacer(Modifier.height(LumaSpacing.xl))

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            PageIndicator(pageCount = PAGE_COUNT, current = page, accent = material.accentColor)
            Spacer(Modifier.height(LumaSpacing.lg))
            GlassButton(
                onClick = {
                    if (page < PAGE_COUNT - 1) page += 1 else onComplete()
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = if (page < PAGE_COUNT - 1) "Continue" else "Get started",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun WelcomePage() {
    val material = LocalGlassMaterial.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        GlassIconContainer(
            icon = Icons.Filled.Build,
            contentDescription = null,
            containerSize = 72.dp,
            iconSize = 34.dp,
            shape = CircleShape,
            tint = material.accentColor,
        )
        Spacer(Modifier.height(LumaSpacing.xl))
        Text(
            text = "Luma OS",
            style = MaterialTheme.typography.headlineMedium,
            color = material.contentColor,
        )
        Spacer(Modifier.height(LumaSpacing.sm))
        Text(
            text = "A Liquid Glass design language for Android — translucent, layered " +
                "and adaptive, built from real Android APIs rather than a skin.",
            style = MaterialTheme.typography.bodyMedium,
            color = material.mutedContentColor,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(LumaSpacing.xl))
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "What this build contains",
                style = MaterialTheme.typography.titleSmall,
                color = material.contentColor,
            )
            Spacer(Modifier.height(LumaSpacing.sm))
            PhaseOneBullet("A real glass renderer with three capability-gated profiles")
            PhaseOneBullet("Device capability detection and an honest support readout")
            PhaseOneBullet("Room database, DataStore preferences and a permission model")
            PhaseOneBullet("A versioned, allowlisted IPC contract for Luma Assistant")
        }
    }
}

@Composable
private fun PhaseOneBullet(text: String) {
    val material = LocalGlassMaterial.current
    Row(verticalAlignment = Alignment.Top) {
        Text(
            text = "•",
            style = MaterialTheme.typography.bodyMedium,
            color = material.accentColor,
        )
        Spacer(Modifier.width(LumaSpacing.sm))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = material.mutedContentColor,
        )
    }
}

@Composable
private fun DevicePage(
    device: DeviceCapabilities,
    capabilities: GlassCapabilities,
    recommendedProfile: RenderingProfile,
) {
    val material = LocalGlassMaterial.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        GlassIconContainer(
            icon = Icons.Filled.Settings,
            contentDescription = null,
            containerSize = 72.dp,
            iconSize = 34.dp,
            shape = CircleShape,
            tint = material.accentColor,
        )
        Spacer(Modifier.height(LumaSpacing.xl))
        Text(
            text = "Built for this device",
            style = MaterialTheme.typography.headlineMedium,
            color = material.contentColor,
        )
        Spacer(Modifier.height(LumaSpacing.sm))
        Text(
            text = "Luma measures what your hardware can really do and picks the highest " +
                "rendering profile it can honestly sustain. It never reports a capability " +
                "the device does not have.",
            style = MaterialTheme.typography.bodyMedium,
            color = material.mutedContentColor,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(LumaSpacing.xl))
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            DeviceRow("Detected profile", recommendedProfile.name)
            DeviceRow("Android", "${device.release} (API ${device.sdkInt})")
            DeviceRow("Memory class", "${device.memoryClassMb} MB")
            DeviceRow("Backdrop blur", if (capabilities.supportsBackdropBlur) "Available" else "Not available")
            DeviceRow(
                "Cross-window blur",
                when {
                    capabilities.supportsCrossWindowBlur -> "Enabled by this device"
                    capabilities.supportsBackdropBlur -> "Not enabled by this device"
                    else -> "Not available"
                },
            )
            DeviceRow("Low RAM device", if (device.isLowRamDevice) "Yes" else "No")
            DeviceRow("Layout", if (device.isTablet) "Tablet" else "Phone")
            Spacer(Modifier.height(LumaSpacing.sm))
            Text(
                text = RenderingProfileRecommender.explain(capabilities, recommendedProfile),
                style = MaterialTheme.typography.bodySmall,
                color = material.mutedContentColor,
            )
        }
    }
}

@Composable
private fun DeviceRow(label: String, value: String) {
    val material = LocalGlassMaterial.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = material.mutedContentColor,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = material.contentColor,
        )
    }
}

@Composable
private fun ControlPage() {
    val material = LocalGlassMaterial.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        GlassIconContainer(
            icon = Icons.Filled.Lock,
            contentDescription = null,
            containerSize = 72.dp,
            iconSize = 34.dp,
            shape = CircleShape,
            tint = material.accentColor,
        )
        Spacer(Modifier.height(LumaSpacing.xl))
        Text(
            text = "You stay in control",
            style = MaterialTheme.typography.headlineMedium,
            color = material.contentColor,
        )
        Spacer(Modifier.height(LumaSpacing.sm))
        Text(
            text = "Luma asks for permissions in context, from the screen that needs them — " +
                "never up front, and never all at once.",
            style = MaterialTheme.typography.bodyMedium,
            color = material.mutedContentColor,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(LumaSpacing.xl))
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            PhaseOneBullet("Settings and layouts stay on this device")
            PhaseOneBullet("No account, no telemetry, no network calls in Phase 1")
            PhaseOneBullet("Where Android forbids an operation, Luma opens the real Settings screen")
            PhaseOneBullet("Sensitive assistant actions always require your confirmation")
        }
    }
}

@Composable
private fun PageIndicator(pageCount: Int, current: Int, accent: androidx.compose.ui.graphics.Color) {
    val material = LocalGlassMaterial.current
    Row(horizontalArrangement = Arrangement.spacedBy(LumaSpacing.sm)) {
        repeat(pageCount) { index ->
            val selected = index == current
            Box(
                Modifier
                    .size(width = if (selected) 22.dp else 8.dp, height = 8.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) accent else material.contentColor.copy(alpha = 0.25f),
                    ),
            )
        }
    }
}

private const val PAGE_COUNT = 3
