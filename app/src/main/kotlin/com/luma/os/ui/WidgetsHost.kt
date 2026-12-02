package com.luma.os.ui

import android.app.Activity
import android.view.View
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.luma.core.database.widgets.WidgetConfiguration
import com.luma.core.design.LumaSpacing
import com.luma.core.glass.GlassCard
import com.luma.core.permissions.PermissionId
import com.luma.core.permissions.PermissionKind
import com.luma.features.widgets.WidgetStrip
import com.luma.features.widgets.WidgetsSheet
import com.luma.features.widgets.WidgetsViewModel
import com.luma.integrations.android.SystemIntents
import com.luma.integrations.appwidget.AppWidgetOffer
import com.luma.integrations.appwidget.AppWidgetOffers
import com.luma.integrations.appwidget.BindOutcome
import com.luma.integrations.appwidget.HostedWidgetOptions
import com.luma.integrations.appwidget.HostedWidgetRef
import com.luma.integrations.appwidget.HostedWidgetSizing
import com.luma.os.LumaGraph
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * The widgets above the app grid on the page being shown.
 *
 * Owns the things a feature module must not: the Home lifecycle (Luma's widgets read data
 * only between resume and pause, and the AppWidget host delivers updates only while
 * listening — so nothing runs while Luma is in the background) and Android's permission
 * dialogs. Shares its ViewModel with [WidgetsSheetHost] — both are composed by the same
 * activity, so the strip and the picker never disagree.
 */
@Composable
fun HomeWidgetStrip(page: Int, onOpenWidgets: () -> Unit) {
    val viewModel: WidgetsViewModel = viewModel(factory = LumaGraph.widgetsViewModelFactory())
    val state by viewModel.state.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    viewModel.show()
                    LumaGraph.appWidgets.startListening()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    viewModel.hide()
                    LumaGraph.appWidgets.stopListening()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.hide()
            LumaGraph.appWidgets.stopListening()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        viewModel.onPermissionResult(PermissionId.CALENDAR, granted)
    }

    WidgetStrip(
        onPage = state.onPage(page),
        content = state.content,
        onMediaToggle = viewModel::mediaToggle,
        onMediaNext = viewModel::mediaNext,
        onRequestCalendarAccess = {
            PermissionId.CALENDAR.androidPermission?.let(permissionLauncher::launch)
        },
        hosted = { configuration -> HostedWidget(configuration, onOpenWidgets) },
    )
}

/**
 * A widget another app published, drawn by that app through Android's `AppWidgetHostView`.
 * Full width; height is the provider's minimum for this device. The size the layout gave
 * it goes back to the provider so responsive widgets can adapt. Long-press opens the
 * widget picker, where it can be removed. If Android no longer knows the id (provider
 * uninstalled, binding lost), the card says so instead of drawing an empty box.
 */
@Composable
private fun HostedWidget(configuration: WidgetConfiguration, onOpenWidgets: () -> Unit) {
    val ref = remember(configuration.options) { HostedWidgetOptions.decode(configuration.kind, configuration.options) }
    val (label, appLabel) = HostedWidgetOptions.names(configuration.options)
    if (ref == null) {
        UnavailableHostedWidget(label, appLabel, "This widget's record is damaged — remove it in the widget picker.", onOpenWidgets)
        return
    }
    val info = remember(ref.appWidgetId) { LumaGraph.appWidgets.info(ref.appWidgetId) }
    if (info == null) {
        UnavailableHostedWidget(label, appLabel, "Android no longer has this widget — its app may be gone. Remove it in the widget picker.", onOpenWidgets)
        return
    }
    val density = LocalDensity.current
    // The activity's context, not the application's: widgets take their theme from it.
    val context = LocalContext.current
    val view: View? = remember(ref.appWidgetId, context) { LumaGraph.appWidgets.createView(context, ref.appWidgetId, onLongPress = onOpenWidgets) }
    if (view == null) {
        UnavailableHostedWidget(label, appLabel, "This widget could not be started. Remove it in the widget picker and add it again.", onOpenWidgets)
        return
    }
    AndroidView(
        factory = { view },
        modifier = Modifier
            .fillMaxWidth()
            .height(info.minHeightDp.dp)
            .onSizeChanged { size ->
                with(density) {
                    LumaGraph.appWidgets.updateSize(ref.appWidgetId, size.width.toDp().value.roundToInt(), size.height.toDp().value.roundToInt())
                }
            },
    )
}

/**
 * Honest placeholder for a hosted widget that cannot be drawn: what it was, why it is
 * blank, and a tap that opens the picker where it can be removed.
 */
@Composable
private fun UnavailableHostedWidget(label: String, appLabel: String?, reason: String, onOpenWidgets: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth().height(HostedWidgetSizing.MIN_HEIGHT_DP.dp), onClick = onOpenWidgets) {
        Text(
            text = "$label${appLabel?.let { " · $it" } ?: ""}\n$reason",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(LumaSpacing.md),
        )
    }
}

/** The widget picker for one page, over the Home screen. Also where other apps' widgets are added. */
@Composable
fun WidgetsSheetHost(visible: Boolean, page: Int, onDismiss: () -> Unit) {
    val viewModel: WidgetsViewModel = viewModel(factory = LumaGraph.widgetsViewModelFactory())
    val state by viewModel.state.collectAsStateWithLifecycle()

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        viewModel.onPermissionResult(PermissionId.CALENDAR, granted)
    }

    // Other apps' widgets: read once per opening of the sheet, off the main thread.
    val offers by produceState<List<AppWidgetOffer>?>(initialValue = null, visible) {
        if (!visible) return@produceState
        value = withContext(LumaGraph.dispatchers.io) { runCatching { LumaGraph.appWidgets.offers() }.getOrDefault(emptyList()) }
    }
    val grouped = remember(offers) { offers?.let { AppWidgetOffers.group(it) } ?: emptyList() }

    // The bind/configure dance with Android, kept across the activity results.
    var pending by remember { mutableStateOf<PendingHosted?>(null) }

    val configureLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val current = pending ?: return@rememberLauncherForActivityResult
        pending = null
        if (result.resultCode == Activity.RESULT_OK) {
            placeOrRelease(current, viewModel)
        } else {
            LumaGraph.appWidgets.release(current.appWidgetId)
            viewModel.notify("Setup was cancelled — nothing was added")
        }
    }

    val bindLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val current = pending ?: return@rememberLauncherForActivityResult
        if (result.resultCode != Activity.RESULT_OK) {
            pending = null
            LumaGraph.appWidgets.release(current.appWidgetId)
            viewModel.notify("Nothing was added — Android's permission was declined")
            return@rememberLauncherForActivityResult
        }
        val configure = LumaGraph.appWidgets.configureIntent(current.appWidgetId)
        if (configure != null) {
            configureLauncher.launch(configure)
        } else {
            pending = null
            placeOrRelease(current, viewModel)
        }
    }

    fun addHosted(offer: AppWidgetOffer) {
        val appWidgetId = LumaGraph.appWidgets.allocate()
        val next = PendingHosted(appWidgetId, offer, page)
        when (val outcome = LumaGraph.appWidgets.bind(appWidgetId, offer.provider)) {
            BindOutcome.Bound -> {
                val configure = LumaGraph.appWidgets.configureIntent(appWidgetId)
                if (configure != null) {
                    pending = next
                    configureLauncher.launch(configure)
                } else {
                    placeOrRelease(next, viewModel)
                }
            }

            is BindOutcome.NeedsConfirmation -> {
                pending = next
                bindLauncher.launch(outcome.intent)
            }

            is BindOutcome.Failed -> {
                LumaGraph.appWidgets.release(appWidgetId)
                viewModel.notify(outcome.reason)
            }
        }
    }

    WidgetsSheet(
        visible = visible,
        page = page,
        state = state,
        onAdd = viewModel::add,
        onRemove = { id ->
            // A hosted widget also gives its Android id back; Luma's own just delete the row.
            state.configurations.firstOrNull { it.id == id }?.let { configuration ->
                HostedWidgetOptions.decode(configuration.kind, configuration.options)?.let { LumaGraph.appWidgets.release(it.appWidgetId) }
            }
            viewModel.remove(id)
        },
        onResize = viewModel::resize,
        onRequestPermission = { permission ->
            when (permission.kind) {
                PermissionKind.RUNTIME -> permission.androidPermission?.let(permissionLauncher::launch)
                else -> SystemIntents.openPermissionScreen(LumaGraph.appContext, permission)
                    .onFailure { viewModel.notify("${permission.title} has to be granted in system Settings") }
            }
        },
        onDismiss = onDismiss,
        hostedOffers = grouped,
        hostedLoading = offers == null,
        onAddHosted = ::addHosted,
    )

    NoticeHost(text = state.notice, onConsume = viewModel::consumeNotice)
}

/** Stores the widget, or — if the row filled up meanwhile — gives the Android id back and says why. */
private fun placeOrRelease(pending: PendingHosted, viewModel: WidgetsViewModel) {
    if (!viewModel.place(pending.configuration())) LumaGraph.appWidgets.release(pending.appWidgetId)
}

/** A widget in the middle of being added: its Android id, what was picked, and the page it goes to. */
private class PendingHosted(val appWidgetId: Int, val offer: AppWidgetOffer, val page: Int) {
    fun configuration(): WidgetConfiguration = WidgetConfiguration(
        id = HostedWidgetRef(appWidgetId, offer.provider).configurationId,
        kind = HostedWidgetOptions.KIND,
        page = page,
        widthCells = HostedWidgetSizing.FULL_WIDTH_CELLS,
        heightCells = HostedWidgetSizing.HEIGHT_CELLS,
        options = HostedWidgetOptions.encode(appWidgetId, offer.provider, offer.label, offer.appLabel),
    )
}
