package com.luma.features.lockscreen

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.luma.core.design.LumaSpacing
import com.luma.core.glass.GlassButton
import com.luma.core.glass.GlassCard
import com.luma.core.glass.GlassIconButton
import com.luma.core.glass.GlassInfoCard
import com.luma.core.glass.GlassSectionHeader
import com.luma.core.glass.GlassSwitchRow
import com.luma.core.glass.GlassToolbar

/**
 * Luma's Lock screen page (Phase 10). It says plainly what no app can do about the lock
 * screen, and offers the two things Android does allow — each through the system's own
 * screen, never a switch that only looks like it worked:
 *
 *  - **Screen lock**: whether a PIN / pattern / password is set (`isDeviceSecure`), with
 *    the system Security screen one tap away. Luma cannot set it for the user.
 *  - **Lock now**: the Control Center tile and the Home gesture lock through the
 *    device-admin API, which works only while the user has made Luma a device admin.
 *    "Activate" opens Android's activation screen; "granted" is read back, not assumed.
 *  - **Ambient clock over the lock screen**: a persisted choice the Ambient activity
 *    applies (`setShowWhenLocked`, Android 8.1+); on older releases the row says why it
 *    cannot be switched on.
 *
 * Opening a system screen is the host's job (it needs an Activity and wants the result
 * to re-read the device), so the screen reports intent through its callbacks.
 */
@Composable
fun LockScreenScreen(
    state: LockScreenUiState,
    onToggleShowOverLock: () -> Unit,
    onOpenSecuritySettings: () -> Unit,
    onActivateDeviceAdmin: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val status = state.status

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = LumaSpacing.lg),
    ) {
        Spacer(Modifier.height(LumaSpacing.lg))
        GlassToolbar(
            title = "Lock screen",
            navigationIcon = {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBack,
                )
            },
        )
        Spacer(Modifier.height(LumaSpacing.lg))

        GlassCard {
            Text(
                text = "No app can replace Android's lock screen — that takes the phone maker's signature, and Luma does not pretend " +
                    "otherwise. What Android does allow, Luma does for real: lock the screen now, keep the Ambient clock visible over " +
                    "the lock screen, and tell you whether a screen lock is set. Each of these goes through the system's own screen.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Spacer(Modifier.height(LumaSpacing.lg))

        GlassCard {
            GlassSectionHeader(title = "Screen lock")
            Text(
                text = if (status.deviceSecure) {
                    "A PIN, pattern or password is set. Lock now locks the phone; unlocking is Android's own step."
                } else {
                    "No screen lock is set, so anyone who picks up this phone can open it — and Android's Lock now only puts it to sleep."
                },
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(LumaSpacing.sm))
            if (!status.deviceSecure) {
                Text(
                    text = "Luma cannot set a screen lock for you; the system's Security screen can.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(LumaSpacing.sm))
                GlassButton(onClick = onOpenSecuritySettings) { Text(text = "Open security settings") }
            }
        }
        Spacer(Modifier.height(LumaSpacing.md))

        GlassCard {
            GlassSectionHeader(title = "Lock now")
            Text(
                text = "The Control Center tile “Lock” and the Home gesture target “Lock screen” lock through Android's device-admin API — " +
                    "the only way an app may lock a device.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(LumaSpacing.sm))
            if (status.canLockNow) {
                Text(
                    text = "Device admin: granted. Luma asked for one policy — lock the screen — and uses nothing else. " +
                        "Withdraw it any time in Settings → Security → Device admin apps; Android asks you to before uninstalling Luma.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    text = "Not yet a device admin, so the tile and the gesture ask for it instead of locking. Android shows its own " +
                        "activation screen and lists that single policy; until you accept, Luma reports Lock now as unavailable.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(LumaSpacing.sm))
                GlassButton(onClick = onActivateDeviceAdmin) { Text(text = "Activate device admin") }
            }
        }
        Spacer(Modifier.height(LumaSpacing.md))

        GlassCard {
            GlassSectionHeader(title = "Ambient clock over the lock screen")
            GlassSwitchRow(
                checked = state.showOverLock && status.canShowOverLock,
                onCheckedChange = { onToggleShowOverLock() },
                enabled = status.canShowOverLock,
                title = "Show over lock screen",
                subtitle = if (status.canShowOverLock) {
                    "While the Ambient clock is open it stays visible when the phone locks. The lock screen underneath is still " +
                        "Android's, and unlocking still goes through it."
                } else {
                    "Needs Android 8.1 or newer; this device cannot show an app over the lock screen."
                },
            )
        }
        Spacer(Modifier.height(LumaSpacing.md))

        GlassInfoCard(
            modifier = Modifier.fillMaxWidth(),
            title = "Not possible, and not claimed",
            body = "Replacing the lock screen or its notifications, reading what the keyguard shows, or drawing anything with the " +
                "screen off (an always-on display) — none of these is open to an ordinary app, so none of them is offered here.",
        )
        Spacer(Modifier.height(LumaSpacing.xxl))
    }
}
