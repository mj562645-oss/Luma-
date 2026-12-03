package com.luma.integrations.overlay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UnsupportedAppDetectorTest {

    @Test
    fun `luma itself launchers and keyboards are never floated over`() {
        val launchers = setOf("com.example.launcher")
        val keyboards = setOf("com.example.keyboard")

        assertTrue(UnsupportedAppDetector.isHiddenPackage("com.luma.os", "com.luma.os", launchers, keyboards))
        assertTrue(UnsupportedAppDetector.isHiddenPackage("com.example.launcher", "com.luma.os", launchers, keyboards))
        assertTrue(UnsupportedAppDetector.isHiddenPackage("com.example.keyboard", "com.luma.os", launchers, keyboards))
    }

    @Test
    fun `ordinary apps are not hidden`() {
        assertFalse(UnsupportedAppDetector.isHiddenPackage("com.example.reader", "com.luma.os", emptySet(), emptySet()))
    }

    @Test
    fun `rule is independent of which luma package is configured`() {
        // Test builds and the real APK have different application ids.
        assertTrue(UnsupportedAppDetector.isHiddenPackage("com.luma.os.debug", "com.luma.os.debug", emptySet(), emptySet()))
        assertFalse(UnsupportedAppDetector.isHiddenPackage("com.luma.os.debug", "com.luma.os", emptySet(), emptySet()))
    }
}

class OverlayGeometryTest {

    private val geometry = OverlayGeometry(screenWidthPx = 1080, screenHeightPx = 1920)
    private val bubble = 160
    private val panelWidth = 600
    private val panelHeight = 1020

    @Test
    fun `default position rests against the right edge vertically centred`() {
        val point = geometry.defaultPosition(bubble, bubble)
        assertEquals(OverlayPoint(1080 - bubble - 8, 1920 / 2 - bubble / 2), point)
    }

    @Test
    fun `clamp keeps a window fully on screen`() {
        assertEquals(OverlayPoint(0, 0), geometry.clamp(OverlayPoint(-50, -50), bubble, bubble))
        assertEquals(OverlayPoint(920, 1760), geometry.clamp(OverlayPoint(5000, 5000), bubble, bubble))
        assertEquals(OverlayPoint(400, 300), geometry.clamp(OverlayPoint(400, 300), bubble, bubble))
    }

    @Test
    fun `clamp never produces a negative origin when the window is larger than the screen`() {
        assertEquals(OverlayPoint(0, 0), geometry.clamp(OverlayPoint(10, 10), 2000, 3000))
    }

    @Test
    fun `moveBy applies the delta and clamps`() {
        assertEquals(OverlayPoint(110, 90), geometry.moveBy(OverlayPoint(100, 100), 10.6f, -10.2f, bubble, bubble))
        assertEquals(OverlayPoint(0, 0), geometry.moveBy(OverlayPoint(10, 10), -500f, -500f, bubble, bubble))
    }

    @Test
    fun `snapToEdge picks the nearer vertical edge and keeps the height`() {
        assertEquals(OverlayPoint(0, 500), geometry.snapToEdge(OverlayPoint(300, 500), bubble, bubble))
        assertEquals(OverlayPoint(1080 - bubble, 500), geometry.snapToEdge(OverlayPoint(600, 500), bubble, bubble))
    }

    @Test
    fun `panel anchors centred under the bubble`() {
        val anchor = geometry.panelAnchor(OverlayPoint(300, 300), bubble, panelWidth, panelHeight)
        assertEquals(OverlayPoint(300 + bubble / 2 - panelWidth / 2, 300 + bubble + 12), anchor)
    }

    @Test
    fun `centring yields to staying fully on screen`() {
        // Centred on a bubble near the right edge, a 600 px panel would hang 200 px off a 1080 px screen.
        val anchor = geometry.panelAnchor(OverlayPoint(900, 300), bubble, panelWidth, panelHeight)
        assertEquals(OverlayPoint(1080 - panelWidth, 300 + bubble + 12), anchor)
    }

    @Test
    fun `panel flips above the bubble when there is no room below`() {
        val bubblePoint = OverlayPoint(50, 1700)
        val anchor = geometry.panelAnchor(bubblePoint, bubble, panelWidth, panelHeight)
        assertEquals(OverlayPoint(0, 1700 - panelHeight - 12), anchor)
    }

    @Test
    fun `panel stays fully on screen`() {
        val anchor = geometry.panelAnchor(OverlayPoint(1000, 1800), bubble, panelWidth, panelHeight)
        assertTrue(anchor.x >= 0 && anchor.x + panelWidth <= 1080)
        assertTrue(anchor.y >= 0 && anchor.y + panelHeight <= 1920)
    }
}
