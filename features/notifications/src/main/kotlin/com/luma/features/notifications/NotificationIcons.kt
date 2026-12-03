package com.luma.features.notifications

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Icons `material-icons-core` does not ship, drawn here the way the Control Center draws its own.
 * `Icon` tints the result, so only the geometry matters.
 */
internal object NotificationIcons {

    /**
     * A bell cut by a diagonal slash: "this app's notifications are not shown in Luma".
     * The slash is a thin rotated rectangle in the same path under even-odd fill, so it leaves a
     * gap across the bell and still shows where it sticks out past the bell's outline.
     */
    val NotificationsOff: ImageVector by lazy {
        ImageVector.Builder(
            name = "NotificationsOff",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) {
            // Bell: shoulders from the top centre down to a flared base, plus the clapper.
            moveTo(6f, 17f)
            verticalLineTo(11f)
            curveTo(6f, 7.7f, 8.7f, 5f, 12f, 5f)
            curveTo(15.3f, 5f, 18f, 7.7f, 18f, 11f)
            verticalLineTo(17f)
            horizontalLineTo(20f)
            verticalLineTo(19f)
            horizontalLineTo(4f)
            verticalLineTo(17f)
            horizontalLineTo(6f)
            close()
            moveTo(10.3f, 20f)
            curveTo(10.5f, 21.1f, 11.2f, 21.5f, 12f, 21.5f)
            curveTo(12.8f, 21.5f, 13.5f, 21.1f, 13.7f, 20f)
            close()
            // Slash: a 3.2-unit wide band along the diagonal from (3.5, 3.5) to (20.5, 20.5).
            moveTo(2.37f, 4.63f)
            lineTo(4.63f, 2.37f)
            lineTo(21.63f, 19.37f)
            lineTo(19.37f, 21.63f)
            close()
        }.build()
    }
}
