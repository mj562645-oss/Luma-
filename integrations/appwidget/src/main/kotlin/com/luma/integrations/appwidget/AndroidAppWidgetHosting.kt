package com.luma.integrations.appwidget

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.View
import com.luma.core.common.log.LumaLog

/**
 * [AppWidgetHosting] over a real `AppWidgetHost` with a fixed host id, so the ids Android
 * hands out survive process death and are the same ones the saved configurations refer to.
 *
 * Every system call is guarded: a provider that disappears mid-flight or a manager that
 * refuses must degrade to "nothing to show", never crash the home screen.
 */
class AndroidAppWidgetHosting(
    private val context: Context,
    private val hostId: Int = DEFAULT_HOST_ID,
) : AppWidgetHosting {

    private val manager: AppWidgetManager get() = AppWidgetManager.getInstance(context)

    /** The long-press callback for the view [host] is about to create in [createView]. */
    private var pendingLongPress: (() -> Unit)? = null

    private val host: AppWidgetHost = object : AppWidgetHost(context, hostId) {
        override fun onCreateView(context: Context, appWidgetId: Int, info: AppWidgetProviderInfo?): AppWidgetHostView =
            HostedAppWidgetView(context, pendingLongPress ?: {})
    }

    override fun offers(): List<AppWidgetOffer> {
        val providers = runCatching { manager.getInstalledProviders() }
            .onFailure { LumaLog.w(TAG, "Widget providers unavailable: ${it.message}") }
            .getOrDefault(emptyList())
        val packageManager = context.packageManager
        val density = context.resources.displayMetrics.density
        return providers.mapNotNull { info ->
            val provider = info.provider ?: return@mapNotNull null
            val appLabel = runCatching { packageManager.getApplicationInfo(provider.packageName, 0).loadLabel(packageManager).toString() }
                .getOrDefault(provider.packageName)
            AppWidgetOffer(
                provider = provider.flattenToString(),
                packageName = provider.packageName,
                appLabel = appLabel,
                label = runCatching { info.loadLabel(packageManager).toString() }.getOrDefault(provider.shortClassName),
                // loadDescription() exists only from Android 12; older releases simply show no description.
                description = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    runCatching { info.loadDescription(context)?.toString() }.getOrNull()
                } else {
                    null
                },
                minWidthDp = HostedWidgetSizing.heightDp(info.minWidth, density),
                minHeightDp = HostedWidgetSizing.heightDp(info.minHeight, density),
                needsConfiguration = info.configure != null,
            )
        }
    }

    override fun info(appWidgetId: Int): HostedWidgetInfo? {
        val info = runCatching { manager.getAppWidgetInfo(appWidgetId) }.getOrNull() ?: return null
        val provider = info.provider ?: return null
        val packageManager = context.packageManager
        return HostedWidgetInfo(
            appWidgetId = appWidgetId,
            provider = provider.flattenToString(),
            label = runCatching { info.loadLabel(packageManager).toString() }.getOrDefault(provider.shortClassName),
            appLabel = runCatching { packageManager.getApplicationInfo(provider.packageName, 0).loadLabel(packageManager).toString() }
                .getOrDefault(provider.packageName),
            minHeightDp = HostedWidgetSizing.heightDp(info.minHeight, context.resources.displayMetrics.density),
            configure = info.configure?.flattenToString(),
        )
    }

    override fun allocate(): Int = host.allocateAppWidgetId()

    override fun bind(appWidgetId: Int, provider: String): BindOutcome {
        val component = ComponentName.unflattenFromString(provider)
            ?: return BindOutcome.Failed("Unknown widget provider")
        val allowed = runCatching { manager.bindAppWidgetIdIfAllowed(appWidgetId, component) }
            .getOrElse { return BindOutcome.Failed(it.message ?: "Android refused to bind the widget") }
        if (allowed) return BindOutcome.Bound
        val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, component)
        return BindOutcome.NeedsConfirmation(intent)
    }

    override fun release(appWidgetId: Int) {
        runCatching { host.deleteAppWidgetId(appWidgetId) }
            .onFailure { LumaLog.w(TAG, "Could not release widget $appWidgetId: ${it.message}") }
    }

    override fun configureIntent(appWidgetId: Int): Intent? {
        val configure = runCatching { manager.getAppWidgetInfo(appWidgetId)?.configure }.getOrNull() ?: return null
        return Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE)
            .setComponent(configure)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
    }

    override fun createView(context: Context, appWidgetId: Int, onLongPress: () -> Unit): View? {
        val info = runCatching { manager.getAppWidgetInfo(appWidgetId) }.getOrNull() ?: return null
        pendingLongPress = onLongPress
        return try {
            // Registers the view with the host, so later RemoteViews updates reach it while listening.
            runCatching { host.createView(context, appWidgetId, info) }
                .onFailure { LumaLog.w(TAG, "Could not create widget $appWidgetId: ${it.message}") }
                .getOrNull()
        } finally {
            pendingLongPress = null
        }
    }

    override fun updateSize(appWidgetId: Int, widthDp: Int, heightDp: Int) {
        val options = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, widthDp)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, widthDp)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, heightDp)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, heightDp)
        }
        runCatching { manager.updateAppWidgetOptions(appWidgetId, options) }
            .onFailure { LumaLog.w(TAG, "Could not size widget $appWidgetId: ${it.message}") }
    }

    override fun startListening() {
        runCatching { host.startListening() }.onFailure { LumaLog.w(TAG, "Widget host could not start listening: ${it.message}") }
    }

    override fun stopListening() {
        runCatching { host.stopListening() }.onFailure { LumaLog.w(TAG, "Widget host could not stop listening: ${it.message}") }
    }

    companion object {
        private const val TAG = "AppWidgetHost"

        /** Luma's host id: Android keys allocated widget ids by (host package, host id). */
        const val DEFAULT_HOST_ID = 1024
    }
}
