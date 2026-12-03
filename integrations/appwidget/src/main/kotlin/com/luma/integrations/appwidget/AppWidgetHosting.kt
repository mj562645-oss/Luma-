package com.luma.integrations.appwidget

import android.content.Context
import android.content.Intent
import android.view.View

/**
 * One widget another app offers, as the picker lists it. [provider] is the provider's
 * `ComponentName`, flattened — the stable identity Android knows it by.
 */
data class AppWidgetOffer(
    val provider: String,
    val packageName: String,
    val appLabel: String,
    val label: String,
    val description: String?,
    /** The widget's minimum size on this device, already in dp. */
    val minWidthDp: Int,
    val minHeightDp: Int,
    /** The widget has its own setup screen Android wants run before it is shown. */
    val needsConfiguration: Boolean,
)

/** Identifies a widget Luma hosts on behalf of another app. */
data class HostedWidgetRef(val appWidgetId: Int, val provider: String) {
    /** The id under which the widget's configuration row is stored. */
    val configurationId: String get() = "${HostedWidgetOptions.KIND}:$appWidgetId"
}

/** How [AppWidgetHosting.bind] ended. */
sealed interface BindOutcome {
    /** The host was allowed to bind outright; the widget can be shown now. */
    data object Bound : BindOutcome

    /**
     * Android must ask the user first. Start [intent] for result: `RESULT_OK` means bound,
     * `RESULT_CANCELED` means declined and the id must be released.
     */
    data class NeedsConfirmation(val intent: Intent) : BindOutcome

    data class Failed(val reason: String) : BindOutcome
}

/** What the system knows about a bound widget, read back when it is drawn. */
data class HostedWidgetInfo(
    val appWidgetId: Int,
    val provider: String,
    val label: String,
    val appLabel: String,
    val minHeightDp: Int,
    val configure: String?,
)

/**
 * What Luma needs from Android to show another app's widget. Everything here maps onto
 * `AppWidgetHost` / `AppWidgetManager`; nothing is emulated. An ordinary app can do all of
 * it — the one thing it cannot do is bind silently: Android shows its own confirmation the
 * first time, and the widget's own app draws the content.
 */
interface AppWidgetHosting {
    /** Every widget other apps on this device offer; empty when there are none or the system refuses. */
    fun offers(): List<AppWidgetOffer>

    /** The bound widget, or `null` when the id is unknown (released, provider uninstalled). */
    fun info(appWidgetId: Int): HostedWidgetInfo?

    /** Reserves a fresh id; release it again if the widget is never placed. */
    fun allocate(): Int

    /** Binds [appWidgetId] to [provider], or explains what Android needs first. */
    fun bind(appWidgetId: Int, provider: String): BindOutcome

    /** Gives the id back to Android along with the binding. */
    fun release(appWidgetId: Int)

    /** The widget's own setup screen, when it has one — to start for result before showing it. */
    fun configureIntent(appWidgetId: Int): Intent?

    /** A view hosting the widget, or `null` when the id is no longer bound. Long-press reports through [onLongPress]. */
    fun createView(context: Context, appWidgetId: Int, onLongPress: () -> Unit): View?

    /** Tells the provider the size the host gave the widget, so responsive widgets adapt. */
    fun updateSize(appWidgetId: Int, widthDp: Int, heightDp: Int)

    /** Deliver updates while Home is in front; stop otherwise. Both on the main thread. */
    fun startListening()

    fun stopListening()
}

/**
 * How a hosted widget is recorded in a `WidgetConfiguration`: [KIND] as the kind, the
 * Android id, the provider and the display names in the options map. The names are kept so
 * the picker can label the row even after the provider is gone.
 */
object HostedWidgetOptions {
    const val KIND: String = "appwidget"
    const val APP_WIDGET_ID: String = "appWidgetId"
    const val PROVIDER: String = "provider"
    const val LABEL: String = "label"
    const val APP_LABEL: String = "appLabel"

    fun encode(appWidgetId: Int, provider: String, label: String, appLabel: String): Map<String, String> = mapOf(
        APP_WIDGET_ID to appWidgetId.toString(),
        PROVIDER to provider,
        LABEL to label,
        APP_LABEL to appLabel,
    )

    /** The reference a hosted configuration carries, or `null` for Luma's own widgets / bad rows. */
    fun decode(kind: String, options: Map<String, String>): HostedWidgetRef? {
        if (kind != KIND) return null
        val id = options[APP_WIDGET_ID]?.toIntOrNull() ?: return null
        val provider = options[PROVIDER]?.takeIf { it.isNotBlank() } ?: return null
        if (id <= 0) return null
        return HostedWidgetRef(id, provider)
    }

    /** Display names from the row, for the picker's "on this page" list. */
    fun names(options: Map<String, String>): Pair<String, String?> =
        (options[LABEL]?.takeIf { it.isNotBlank() } ?: "Android widget") to options[APP_LABEL]?.takeIf { it.isNotBlank() }
}

/** Sizing of a hosted widget: full row width, height from the provider's minimum, clamped. */
object HostedWidgetSizing {
    /** Hosted widgets take the whole widget row: most are designed for it and nothing is drawn cut off. */
    const val FULL_WIDTH_CELLS: Int = 4
    const val HEIGHT_CELLS: Int = 1
    const val MIN_HEIGHT_DP: Int = 48
    const val MAX_HEIGHT_DP: Int = 320

    /**
     * `AppWidgetProviderInfo.minHeight` is in pixels at the device's density (the system
     * scales the provider's dp when it parses the metadata), so dp = px / density.
     * Clamped: a misdeclared 0 would be invisible, a huge one would eat the page.
     */
    fun heightDp(minHeightPx: Int, density: Float): Int {
        if (density <= 0f) return MIN_HEIGHT_DP
        return (minHeightPx / density).toInt().coerceIn(MIN_HEIGHT_DP, MAX_HEIGHT_DP)
    }
}

/** The picker's "from other apps" list: apps A–Z, widgets A–Z within an app. Pure. */
object AppWidgetOffers {
    /** Groups by app label ignoring case ("Weather" and "weather" are one app), showing the first spelling seen. */
    fun group(offers: List<AppWidgetOffer>): List<Pair<String, List<AppWidgetOffer>>> =
        offers
            .groupBy { it.appLabel.lowercase() }
            .map { (_, widgets) ->
                displayName(widgets) to widgets.sortedWith(
                    Comparator<AppWidgetOffer> { a, b -> caseInsensitive.compare(a.label, b.label) }.thenBy { it.provider },
                )
            }
            .sortedWith(Comparator<Pair<String, List<AppWidgetOffer>>> { a, b -> caseInsensitive.compare(a.first, b.first) })

    /** java.lang.String's case-insensitive order: "Maps" sorts as "maps". */
    private val caseInsensitive: Comparator<String> = java.lang.String.CASE_INSENSITIVE_ORDER

    /** The group's name: a capitalised spelling if the app has one (launcher style), else the first seen. */
    private fun displayName(widgets: List<AppWidgetOffer>): String =
        widgets.firstOrNull { it.appLabel.firstOrNull()?.isUpperCase() == true }?.appLabel ?: widgets.first().appLabel
}
