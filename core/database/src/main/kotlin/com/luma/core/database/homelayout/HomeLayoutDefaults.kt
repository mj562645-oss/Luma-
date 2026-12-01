package com.luma.core.database.homelayout

/**
 * First-run arrangement. Pure, so "what does a fresh home screen look like" is a unit
 * test rather than a device experiment.
 *
 * The dock prefers well-known communication/browser/camera packages when they are
 * installed — the apps people reach for from a home screen — and fills any remaining
 * dock slots from the alphabetical list. The rest of the apps fill page 0 top-to-bottom
 * and spill onto further pages up to [maxPages]; anything beyond stays reachable from
 * the app drawer and can be pinned with a long-press.
 */
object HomeLayoutDefaults {

    /** Ordered preference for dock apps; first match per group wins. */
    private val DOCK_PREFERENCE: List<List<String>> = listOf(
        listOf("com.android.dialer", "com.google.android.dialer", "com.samsung.android.dialer", "com.oneplus.dialer"),
        listOf("com.android.mms", "com.google.android.apps.messaging", "com.samsung.android.messaging", "com.oneplus.mms"),
        listOf("com.android.chrome", "com.android.browser", "com.sec.android.app.sbrowser", "org.mozilla.firefox", "com.brave.browser"),
        listOf("com.android.camera", "com.google.android.GoogleCamera", "com.sec.android.app.camera", "com.oneplus.camera"),
        listOf("com.android.settings"),
    )

    fun populate(
        packageNames: List<String>,
        pageCapacity: Int,
        dockCapacity: Int = HomeLayoutSnapshot.DOCK_CAPACITY,
        maxPages: Int = 3,
    ): List<HomeItem> {
        val available = packageNames.distinct()
        if (available.isEmpty()) return emptyList()

        val dock: MutableList<String> = ArrayList(dockCapacity)
        DOCK_PREFERENCE.forEach { group ->
            if (dock.size >= dockCapacity) return@forEach
            group.firstOrNull { it in available && it !in dock }?.let { dock += it }
        }
        available.forEach { if (dock.size < dockCapacity && it !in dock) dock += it }

        val pageApps = available.filter { it !in dock }.take((pageCapacity * maxPages).coerceAtLeast(0))

        val items = ArrayList<HomeItem>(dock.size + pageApps.size)
        dock.forEachIndexed { index, pkg -> items += HomeItem(pkg, HomeArea.DOCK, page = 0, slot = index) }
        pageApps.forEachIndexed { index, pkg ->
            items += HomeItem(pkg, HomeArea.PAGE, page = index / pageCapacity, slot = index % pageCapacity)
        }
        return items
    }
}
