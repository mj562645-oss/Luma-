package com.luma.integrations.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import com.luma.core.common.log.LumaLog

/**
 * The one place Luma adds a window above other apps.
 *
 * Everything here is the plain `TYPE_APPLICATION_OVERLAY` recipe with the flags that
 * keep the promise in the permission rationale:
 *
 *  - `FLAG_NOT_TOUCH_MODAL` — touches outside this window go to the app below;
 *  - `FLAG_NOT_FOCUSABLE` — the app below keeps keyboard focus and the back button;
 *  - `WRAP_CONTENT` — the window is exactly as large as the controls, never more.
 *
 * There is no screen capture, no accessibility service and no workaround if the user
 * has not granted "Display over other apps": [show] simply returns `false`.
 *
 * Main thread only.
 */
internal class FloatingControlsWindow(
    context: Context,
    private val appContext: Context = context.applicationContext,
) {

    private val windowManager: WindowManager? = appContext.getSystemService(WindowManager::class.java)
    private val density: Float = appContext.resources.displayMetrics.density
    private val geometry = OverlayGeometry(
        screenWidthPx = appContext.resources.displayMetrics.widthPixels,
        screenHeightPx = appContext.resources.displayMetrics.heightPixels,
    )

    private val bubbleSizePx: Int = dp(BUBBLE_DP)
    private val panelWidthPx: Int = dp(PANEL_DP)

    private var root: FrameLayout? = null
    private var composeView: ComposeView? = null
    private var owners: OverlayViewTreeOwners? = null
    private var params: WindowManager.LayoutParams? = null

    private var bubblePosition: OverlayPoint = geometry.defaultPosition(bubbleSizePx, bubbleSizePx)
    private var panelPosition: OverlayPoint = OverlayPoint(0, 0)
    private var panelHeightPx: Int = dp(PANEL_ESTIMATED_HEIGHT_DP)
    private var expanded: Boolean = false

    val isShowing: Boolean get() = root != null

    /**
     * Adds the window with [content] (or leaves an existing one as is — content observes
     * its own state). Returns `false` when the overlay permission is missing or the
     * system refused the window, in which case nothing is on screen.
     */
    fun show(content: @Composable () -> Unit): Boolean {
        if (root != null) return true
        if (!Settings.canDrawOverlays(appContext)) {
            LumaLog.w(TAG, "Display over other apps not granted — floating controls stay hidden")
            return false
        }
        val windowManager = windowManager ?: return false

        val root = FrameLayout(appContext)
        val owners = OverlayViewTreeOwners().also { it.installOn(root) }
        val composeView = ComposeView(appContext).apply { setContent(content) }
        root.addView(composeView)
        root.addOnLayoutChangeListener { view, _, _, _, _, _, _, _, _ -> onLaidOut(view.measuredHeight) }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = bubblePosition.x
            y = bubblePosition.y
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING
            title = WINDOW_TITLE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_NEVER
            }
        }

        this.root = root
        this.composeView = composeView
        this.owners = owners
        this.params = params
        this.expanded = false
        this.panelHeightPx = dp(PANEL_ESTIMATED_HEIGHT_DP)

        return runCatching {
            owners.onAttached()
            windowManager.addView(root, params)
            true
        }.getOrElse { error ->
            LumaLog.e(TAG, "Could not add the floating controls window", error)
            this.root = null
            this.composeView = null
            this.owners = null
            this.params = null
            false
        }
    }

    fun setExpanded(expanded: Boolean) {
        if (this.expanded == expanded) return
        this.expanded = expanded
        reposition()
    }

    /** Moves the visible window (bubble or panel) by a drag delta in pixels. */
    fun moveBy(dxPx: Float, dyPx: Float) {
        if (expanded) {
            panelPosition = geometry.moveBy(panelPosition, dxPx, dyPx, panelWidthPx, panelHeightPx)
        } else {
            bubblePosition = geometry.moveBy(bubblePosition, dxPx, dyPx, bubbleSizePx, bubbleSizePx)
        }
        applyPosition()
    }

    /** Ends a drag: the bubble rests against the nearer edge; the panel stays where dropped. */
    fun snapToEdge() {
        if (!expanded) {
            bubblePosition = geometry.snapToEdge(bubblePosition, bubbleSizePx, bubbleSizePx)
        }
        applyPosition()
    }

    fun hide() {
        val root = root ?: return
        val composeView = composeView
        composeView?.disposeComposition()
        runCatching { windowManager?.removeView(root) }
            .onFailure { LumaLog.e(TAG, "Could not remove the floating controls window", it) }
        owners?.onRemoved()
        this.root = null
        this.composeView = null
        this.owners = null
        this.params = null
        this.expanded = false
    }

    private fun onLaidOut(heightPx: Int) {
        if (!expanded || heightPx <= 0 || heightPx == panelHeightPx) return
        panelHeightPx = heightPx
        reposition()
    }

    private fun reposition() {
        if (expanded) {
            panelPosition = geometry.panelAnchor(bubblePosition, bubbleSizePx, panelWidthPx, panelHeightPx)
        }
        applyPosition()
    }

    private fun applyPosition() {
        val root = root ?: return
        val params = params ?: return
        val position = if (expanded) panelPosition else bubblePosition
        params.x = position.x
        params.y = position.y
        runCatching { windowManager?.updateViewLayout(root, params) }
            .onFailure { LumaLog.e(TAG, "Could not move the floating controls window", it) }
    }

    private fun dp(value: Int): Int = (value * density + 0.5f).toInt()

    private companion object {
        const val TAG = "FloatingControls"
        const val WINDOW_TITLE = "LumaFloatingControls"
        const val BUBBLE_DP = 56
        const val PANEL_DP = 296
        const val PANEL_ESTIMATED_HEIGHT_DP = 340
    }
}
