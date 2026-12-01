package com.luma.integrations.overlay

/** Pixel position of the overlay window's top-left corner, screen coordinates. */
data class OverlayPoint(val x: Int, val y: Int)

/**
 * Pure geometry for the floating window: keep it fully on screen, snap it to the nearer
 * vertical edge when a drag ends, and anchor the expanded panel under the bubble.
 *
 * Working in raw pixels with the measured sizes handed in keeps this testable without a
 * device; the window converts dp once, at the call site.
 */
data class OverlayGeometry(val screenWidthPx: Int, val screenHeightPx: Int) {

    /** Default resting place: right edge, vertically centred. */
    fun defaultPosition(widthPx: Int, heightPx: Int): OverlayPoint = clamp(
        OverlayPoint(screenWidthPx - widthPx - EDGE_MARGIN_PX, screenHeightPx / 2 - heightPx / 2),
        widthPx,
        heightPx,
    )

    fun clamp(point: OverlayPoint, widthPx: Int, heightPx: Int): OverlayPoint {
        val maxX = (screenWidthPx - widthPx).coerceAtLeast(0)
        val maxY = (screenHeightPx - heightPx).coerceAtLeast(0)
        return OverlayPoint(point.x.coerceIn(0, maxX), point.y.coerceIn(0, maxY))
    }

    fun moveBy(point: OverlayPoint, dx: Float, dy: Float, widthPx: Int, heightPx: Int): OverlayPoint =
        clamp(OverlayPoint(point.x + dx.toInt(), point.y + dy.toInt()), widthPx, heightPx)

    /**
     * Where a dragged window should rest: against whichever vertical edge is nearer,
     * keeping the vertical position the user chose.
     */
    fun snapToEdge(point: OverlayPoint, widthPx: Int, heightPx: Int): OverlayPoint {
        val snappedX = if (point.x + widthPx / 2 < screenWidthPx / 2) 0 else (screenWidthPx - widthPx).coerceAtLeast(0)
        return clamp(OverlayPoint(snappedX, point.y), widthPx, heightPx)
    }

    /**
     * Panel position: horizontally centred on the bubble, below it; above it when there
     * is no room below; then clamped fully on screen.
     */
    fun panelAnchor(
        bubble: OverlayPoint,
        bubbleSizePx: Int,
        panelWidthPx: Int,
        panelHeightPx: Int,
    ): OverlayPoint {
        val centredX = bubble.x + bubbleSizePx / 2 - panelWidthPx / 2
        val belowY = bubble.y + bubbleSizePx + GAP_PX
        val aboveY = bubble.y - panelHeightPx - GAP_PX
        val y = if (belowY + panelHeightPx <= screenHeightPx || aboveY < 0) belowY else aboveY
        return clamp(OverlayPoint(centredX, y), panelWidthPx, panelHeightPx)
    }

    private companion object {
        const val EDGE_MARGIN_PX = 8
        const val GAP_PX = 12
    }
}
