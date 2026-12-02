package com.luma.os.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.luma.core.permissions.PermissionId
import com.luma.core.permissions.PermissionKind
import com.luma.features.widgets.WidgetStrip
import com.luma.features.widgets.WidgetsSheet
import com.luma.features.widgets.WidgetsViewModel
import com.luma.integrations.android.SystemIntents
import com.luma.os.LumaGraph

/**
 * The widgets above the app grid on the page being shown.
 *
 * Owns the two things a feature module must not: the Home lifecycle (widgets read data
 * only between resume and pause, so nothing ticks while Luma is in the background) and
 * Android's permission dialogs. Shares its ViewModel with [WidgetsSheetHost] — both are
 * composed by the same activity, so the strip and the picker never disagree.
 */
@Composable
fun HomeWidgetStrip(page: Int) {
    val viewModel: WidgetsViewModel = viewModel(factory = LumaGraph.widgetsViewModelFactory())
    val state by viewModel.state.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.show()
                Lifecycle.Event.ON_PAUSE -> viewModel.hide()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.hide()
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
    )
}

/** The widget picker for one page, over the Home screen. */
@Composable
fun WidgetsSheetHost(visible: Boolean, page: Int, onDismiss: () -> Unit) {
    val viewModel: WidgetsViewModel = viewModel(factory = LumaGraph.widgetsViewModelFactory())
    val state by viewModel.state.collectAsStateWithLifecycle()

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        viewModel.onPermissionResult(PermissionId.CALENDAR, granted)
    }

    WidgetsSheet(
        visible = visible,
        page = page,
        state = state,
        onAdd = viewModel::add,
        onRemove = viewModel::remove,
        onResize = viewModel::resize,
        onRequestPermission = { permission ->
            when (permission.kind) {
                PermissionKind.RUNTIME -> permission.androidPermission?.let(permissionLauncher::launch)
                else -> SystemIntents.openPermissionScreen(LumaGraph.appContext, permission)
                    .onFailure { viewModel.notify("${permission.title} has to be granted in system Settings") }
            }
        },
        onDismiss = onDismiss,
    )

    NoticeHost(text = state.notice, onConsume = viewModel::consumeNotice)
}
