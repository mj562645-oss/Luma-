package com.luma.os.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.luma.core.permissions.PermissionId
import com.luma.features.notifications.NotificationsSheet
import com.luma.features.notifications.NotificationsViewModel
import com.luma.integrations.android.SystemIntents
import com.luma.os.LumaGraph

/** The notification sheet over whichever Luma surface is in front. */
@Composable
fun NotificationsHost(visible: Boolean, onDismiss: () -> Unit) {
    val viewModel: NotificationsViewModel = viewModel(factory = LumaGraph.notificationsViewModelFactory())
    val state by viewModel.state.collectAsStateWithLifecycle()

    // The user may have granted access in Settings since the sheet was last shown.
    LaunchedEffect(visible) {
        if (visible) viewModel.refreshAuthorisation()
    }

    NotificationsSheet(
        visible = visible,
        state = state,
        onOpen = viewModel::open,
        onDismissNotification = viewModel::dismiss,
        onShownChange = viewModel::setShown,
        onToggleHistory = viewModel::toggleHistory,
        onClearHistory = viewModel::clearHistory,
        onOpenNotificationAccess = { SystemIntents.openPermissionScreen(LumaGraph.appContext, PermissionId.NOTIFICATION_LISTENER) },
        onDismiss = onDismiss,
    )

    NoticeHost(text = state.notice, onConsume = viewModel::consumeNotice)
}
