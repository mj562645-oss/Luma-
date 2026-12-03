package com.luma.features.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import com.luma.core.design.LumaSpacing
import com.luma.core.glass.GlassButton
import com.luma.core.glass.GlassCard
import com.luma.core.glass.GlassSectionHeader
import com.luma.core.glass.GlassSegmentedControl
import com.luma.core.glass.GlassSegmentedOption
import com.luma.core.glass.GlassSwitchRow
import com.luma.core.glass.LocalGlassMaterial
import com.luma.core.glass.capabilities.GlassCapabilities
import com.luma.core.glass.capabilities.RenderingProfile
import com.luma.core.preferences.RenderingSchedule
import com.luma.integrations.alarms.ExactAlarmCapability

/** Whole hours offered for the two switches; anything else the document may hold is kept but not shown as a preset. */
private val DAY_STARTS = listOf(6, 7, 8, 9)
private val EVENING_STARTS = listOf(20, 21, 22, 23)

/**
 * "Switch automatically": the rendering profile follows the time of day. Honest about
 * the mechanism — the switch is an Android alarm, so without the "Alarms & reminders"
 * grant it can be a few minutes late, and the card says so and links to the grant.
 */
@Composable
fun ProfileScheduleCard(
    schedule: RenderingSchedule,
    exactAlarms: ExactAlarmCapability,
    capabilities: GlassCapabilities,
    onChange: (RenderingSchedule) -> Unit,
    onRequestExactAlarms: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val material = LocalGlassMaterial.current
    GlassCard(modifier = modifier.fillMaxWidth()) {
        GlassSectionHeader("Switch automatically")
        GlassSwitchRow(
            checked = schedule.enabled,
            onCheckedChange = { enabled -> onChange(schedule.copy(enabled = enabled)) },
            title = "Follow the time of day",
            subtitle = "${schedule.eveningProfile} glass from ${formatMinutes(schedule.eveningStartMinutes)}, " +
                "${schedule.dayProfile} from ${formatMinutes(schedule.dayStartMinutes)}",
        )
        if (schedule.enabled) {
            Spacer(Modifier.height(LumaSpacing.sm))
            SwitchRow(
                title = "Day profile starts",
                minutes = schedule.dayStartMinutes,
                presets = DAY_STARTS,
                profile = schedule.dayProfile,
                capabilities = capabilities,
                onTime = { minutes -> onChange(schedule.copy(dayStartMinutes = minutes)) },
                onProfile = { name -> onChange(schedule.copy(dayProfile = name)) },
            )
            Spacer(Modifier.height(LumaSpacing.sm))
            SwitchRow(
                title = "Evening profile starts",
                minutes = schedule.eveningStartMinutes,
                presets = EVENING_STARTS,
                profile = schedule.eveningProfile,
                capabilities = capabilities,
                onTime = { minutes -> onChange(schedule.copy(eveningStartMinutes = minutes)) },
                onProfile = { name -> onChange(schedule.copy(eveningProfile = name)) },
            )
            Spacer(Modifier.height(LumaSpacing.sm))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = exactAlarms.userFacing,
                    style = MaterialTheme.typography.bodySmall,
                    color = material.mutedContentColor,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (exactAlarms == ExactAlarmCapability.INEXACT_ONLY) {
                    Spacer(Modifier.padding(LumaSpacing.xs))
                    GlassButton(onClick = onRequestExactAlarms) { Text("Allow exact alarms") }
                }
            }
            Text(
                text = "After a restart the schedule is re-armed when Luma next runs — as your Home app, that is when the screen first turns on.",
                style = MaterialTheme.typography.labelSmall,
                color = material.mutedContentColor,
            )
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    minutes: Int,
    presets: List<Int>,
    profile: String,
    capabilities: GlassCapabilities,
    onTime: (Int) -> Unit,
    onProfile: (String) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Text(text = title, style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(LumaSpacing.xs))
        GlassSegmentedControl(
            options = presets.map { hour -> GlassSegmentedOption(id = (hour * 60).toString(), label = "%02d:00".format(hour)) },
            selectedId = minutes.toString(),
            onSelect = { option -> option.id.toIntOrNull()?.let(onTime) },
        )
        Spacer(Modifier.height(LumaSpacing.xs))
        GlassSegmentedControl(
            options = RenderingProfile.entries.map { candidate ->
                GlassSegmentedOption(
                    id = candidate.name,
                    label = candidate.name,
                    enabled = capabilities.supports(candidate),
                    disabledReason = if (capabilities.supports(candidate)) null else "Not supported on this device",
                )
            },
            selectedId = profile,
            onSelect = { option -> onProfile(option.id) },
        )
    }
}

private fun formatMinutes(minutes: Int): String = "%02d:%02d".format(minutes / 60, minutes % 60)
