package com.luma.integrations.appwidget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HostedWidgetOptionsTest {

    @Test
    fun `a hosted widget round-trips through the configuration options`() {
        val options = HostedWidgetOptions.encode(appWidgetId = 42, provider = "com.weather/com.weather.TodayProvider", label = "Today", appLabel = "Weather")

        val ref = HostedWidgetOptions.decode(HostedWidgetOptions.KIND, options)

        assertEquals(HostedWidgetRef(42, "com.weather/com.weather.TodayProvider"), ref)
        assertEquals("appwidget:42", ref!!.configurationId)
        assertEquals("Today" to "Weather", HostedWidgetOptions.names(options))
    }

    @Test
    fun `luma's own widgets and broken rows decode to nothing`() {
        assertNull(HostedWidgetOptions.decode("CLOCK", HostedWidgetOptions.encode(1, "p", "l", "a")))
        assertNull(HostedWidgetOptions.decode(HostedWidgetOptions.KIND, emptyMap()))
        assertNull(HostedWidgetOptions.decode(HostedWidgetOptions.KIND, mapOf(HostedWidgetOptions.APP_WIDGET_ID to "7")))
        assertNull(HostedWidgetOptions.decode(HostedWidgetOptions.KIND, mapOf(HostedWidgetOptions.PROVIDER to "p")))
        assertNull(HostedWidgetOptions.decode(HostedWidgetOptions.KIND, mapOf(HostedWidgetOptions.APP_WIDGET_ID to "x", HostedWidgetOptions.PROVIDER to "p")))
        assertNull(HostedWidgetOptions.decode(HostedWidgetOptions.KIND, mapOf(HostedWidgetOptions.APP_WIDGET_ID to "0", HostedWidgetOptions.PROVIDER to "p")))
        assertNull(HostedWidgetOptions.decode(HostedWidgetOptions.KIND, mapOf(HostedWidgetOptions.APP_WIDGET_ID to "5", HostedWidgetOptions.PROVIDER to " ")))
    }

    @Test
    fun `names fall back when the row has none`() {
        assertEquals("Android widget" to null, HostedWidgetOptions.names(emptyMap()))
        assertEquals("Android widget" to null, HostedWidgetOptions.names(mapOf(HostedWidgetOptions.LABEL to " ", HostedWidgetOptions.APP_LABEL to "")))
    }
}

class HostedWidgetSizingTest {

    @Test
    fun `provider pixels become dp at the device density`() {
        // A widget declared 110dp tall is reported as 302px on a 2.75 density screen.
        assertEquals(109, HostedWidgetSizing.heightDp(302, 2.75f))
        assertEquals(110, HostedWidgetSizing.heightDp(110, 1f))
    }

    @Test
    fun `a misdeclared height is clamped so the widget is never invisible or page-sized`() {
        assertEquals(HostedWidgetSizing.MIN_HEIGHT_DP, HostedWidgetSizing.heightDp(0, 3f))
        assertEquals(HostedWidgetSizing.MIN_HEIGHT_DP, HostedWidgetSizing.heightDp(-500, 3f))
        assertEquals(HostedWidgetSizing.MAX_HEIGHT_DP, HostedWidgetSizing.heightDp(100_000, 3f))
        assertEquals(HostedWidgetSizing.MIN_HEIGHT_DP, HostedWidgetSizing.heightDp(300, 0f))
    }

    @Test
    fun `hosted widgets take the whole row`() {
        assertEquals(4, HostedWidgetSizing.FULL_WIDTH_CELLS)
        assertEquals(1, HostedWidgetSizing.HEIGHT_CELLS)
    }
}

class AppWidgetOffersTest {

    private fun offer(app: String, label: String, provider: String = "$app/$label") =
        AppWidgetOffer(provider, app.lowercase(), app, label, null, minWidthDp = 250, minHeightDp = 110, needsConfiguration = false)

    @Test
    fun `offers are grouped by app and sorted ignoring case`() {
        val grouped = AppWidgetOffers.group(
            listOf(offer("weather", "hourly"), offer("Maps", "Traffic"), offer("Weather", "Today"), offer("alarms", "Next alarm")),
        )

        assertEquals(listOf("alarms", "Maps", "Weather"), grouped.map { it.first })
        assertEquals(listOf("hourly", "Today"), grouped.last { it.first == "Weather" }.second.map { it.label })
    }

    @Test
    fun `nothing offered means no groups`() {
        assertTrue(AppWidgetOffers.group(emptyList()).isEmpty())
    }
}
