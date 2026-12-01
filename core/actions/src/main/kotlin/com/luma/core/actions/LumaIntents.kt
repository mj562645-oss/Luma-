package com.luma.core.actions

/**
 * Intent actions that cross module boundaries without a compile dependency.
 *
 * The launcher's HOME activity is declared in `app`; the settings shell (and anything
 * else) reaches it by this action, scoped to Luma's own package so no other app can
 * intercept it. Keep the string in sync with `LauncherActivity`'s intent filter.
 */
object LumaIntents {
    /** Opens Luma's own home screen (the launcher activity), regardless of the default Home. */
    const val ACTION_LUMA_HOME: String = "com.luma.os.action.HOME"
}
