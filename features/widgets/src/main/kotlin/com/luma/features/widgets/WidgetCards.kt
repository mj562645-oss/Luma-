package com.luma.features.widgets

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luma.core.design.LumaSpacing
import com.luma.core.glass.GlassIconButton
import com.luma.core.glass.GlassWidget
import com.luma.core.glass.GlassWidgetSize
import com.luma.core.glass.GlassWidgetStat
import com.luma.features.widgets.model.WidgetContent
import com.luma.features.widgets.model.WidgetFormats

@Composable
internal fun ClockWidget(clock: WidgetContent.Clock?, size: GlassWidgetSize, modifier: Modifier = Modifier) {
    GlassWidget(modifier = modifier, size = size, onClick = null) {
        Text(text = clock?.time ?: "–:–", style = MaterialTheme.typography.displaySmall, maxLines = 1)
        clock?.let {
            Text(it.date, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Not granted yet: the whole card is the request button, and it says why. */
@Composable
internal fun CalendarWidget(
    calendar: WidgetContent.Calendar?,
    size: GlassWidgetSize,
    onRequestAccess: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val granted = calendar?.accessGranted == true
    GlassWidget(
        modifier = modifier,
        title = "Calendar",
        size = size,
        onClick = if (granted) null else onRequestAccess,
        header = {
            Spacer(Modifier.width(LumaSpacing.sm))
            Icon(Icons.Filled.DateRange, contentDescription = null)
        },
    ) {
        when {
            calendar == null -> Placeholder("Reading your calendar…")
            !calendar.accessGranted -> Placeholder("Tap to allow calendar access. Luma shows events only on this device.")
            calendar.lines.isEmpty() -> Placeholder("No events in the next 24 hours")
            else -> Column {
                calendar.lines.take(3).forEach { line ->
                    Row(Modifier.fillMaxWidth().height(20.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = line.title,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(LumaSpacing.sm))
                        Text(text = line.`when`, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
internal fun BatteryWidget(battery: WidgetContent.Battery?, size: GlassWidgetSize, modifier: Modifier = Modifier) {
    GlassWidget(modifier = modifier, size = size, onClick = null) {
        battery?.let {
            GlassWidgetStat(
                value = "${it.summary.level}%",
                label = WidgetFormats.batteryLabel(it.summary).substringAfter("· ").trim(),
                accent = it.summary.isCharging,
            )
        } ?: Placeholder("Reading battery…")
    }
}

@Composable
internal fun MediaWidget(
    media: WidgetContent.Media?,
    size: GlassWidgetSize,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val playing = media?.nowPlaying?.isPlaying == true
    GlassWidget(modifier = modifier, size = size, onClick = null) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = WidgetFormats.mediaTitle(media?.nowPlaying),
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (media?.accessGranted == true) {
                        WidgetFormats.mediaSubtitle(media.nowPlaying)
                    } else {
                        "Needs notification access to see what is playing"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(LumaSpacing.sm))
            GlassIconButton(
                icon = if (playing) WidgetIcons.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (playing) "Pause" else "Play",
                onClick = onToggle,
            )
            GlassIconButton(icon = WidgetIcons.SkipNext, contentDescription = "Next track", onClick = onNext)
        }
    }
}

@Composable
private fun Placeholder(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
}

/** The two transport glyphs `material-icons-core` does not ship. */
internal object WidgetIcons {
    val Pause: ImageVector by lazy {
        filled("Pause") {
            moveTo(7f, 5f)
            horizontalLineTo(10f)
            verticalLineTo(19f)
            horizontalLineTo(7f)
            close()
            moveTo(14f, 5f)
            horizontalLineTo(17f)
            verticalLineTo(19f)
            horizontalLineTo(14f)
            close()
        }
    }

    val SkipNext: ImageVector by lazy {
        filled("SkipNext") {
            moveTo(7f, 5f)
            verticalLineTo(19f)
            lineTo(16f, 12f)
            close()
            moveTo(17f, 5f)
            horizontalLineTo(19f)
            verticalLineTo(19f)
            horizontalLineTo(17f)
            close()
        }
    }

    private fun filled(name: String, block: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).path(fill = SolidColor(Color.Black), pathBuilder = block).build()
}
