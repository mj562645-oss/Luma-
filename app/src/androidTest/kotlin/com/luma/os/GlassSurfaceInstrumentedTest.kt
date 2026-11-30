package com.luma.os

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.luma.core.design.AuroraBackdrop
import com.luma.core.glass.GlassButton
import com.luma.core.glass.GlassCard
import com.luma.core.glass.GlassScene
import com.luma.core.glass.capabilities.GlassCapabilities
import com.luma.core.glass.capabilities.RenderingProfile
import com.luma.core.theme.LumaTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * On-device test of the Glass Engine's real rendering path.
 *
 * Unit tests cover the material maths; this covers what only a device can show — that a
 * `GlassScene` renders, that glass components lay out inside it, and that interaction
 * reaches the right callback.
 */
class GlassSurfaceInstrumentedTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun glassButtonRendersAndIsClickable() {
        var clicked = false

        composeRule.setContent {
            LumaTheme {
                GlassScene(
                    capabilities = GlassCapabilities.MINIMAL,
                    profile = RenderingProfile.LITE,
                    backdrop = { AuroraBackdrop(it) },
                ) {
                    GlassButton(onClick = { clicked = true }) {
                        Text(text = "Tap me")
                    }
                }
            }
        }

        composeRule.onNodeWithText("Tap me").assertIsDisplayed().performClick()

        assertTrue(clicked)
    }

    @Test
    fun glassCardRendersItsContent() {
        composeRule.setContent {
            LumaTheme {
                GlassScene(
                    capabilities = GlassCapabilities.MINIMAL,
                    profile = RenderingProfile.LITE,
                    backdrop = { AuroraBackdrop(it) },
                ) {
                    GlassCard { Text(text = "Inside the card") }
                }
            }
        }

        composeRule.onNodeWithText("Inside the card").assertIsDisplayed()
    }
}
