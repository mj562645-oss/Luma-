package com.luma.core.design

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/**
 * Luma OS shape scale.
 *
 * Liquid Glass reads as "soft, continuous geometry": radii are deliberately large
 * and stepped so that nested surfaces (card inside panel inside sheet) stay visually
 * concentric. Every value is expressed in dp so the geometry scales with density.
 */
object LumaShapes {

    /** Small chips, tags, icon containers. */
    val small = RoundedCornerShape(12.dp)

    /** Buttons, search fields, list rows. */
    val medium = RoundedCornerShape(18.dp)

    /** The default surface radius used by `GlassSurface`. */
    val glass = RoundedCornerShape(26.dp)

    /** Panels, sheets and dialogs. */
    val large = RoundedCornerShape(32.dp)

    /** Full-round pills (navigation bars, segmented controls). */
    val pill = RoundedCornerShape(percent = 50)

    /** Nested radius: keeps a child visually concentric inside [parent] with [padding] inset. */
    fun nested(parent: androidx.compose.ui.unit.Dp, padding: androidx.compose.ui.unit.Dp): RoundedCornerShape =
        RoundedCornerShape((parent - padding).coerceAtLeast(0.dp))
}
