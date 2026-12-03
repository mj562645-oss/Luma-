package com.luma.integrations.appwidget

import android.appwidget.AppWidgetHostView
import android.content.Context
import android.view.MotionEvent
import android.view.ViewConfiguration
import kotlin.math.hypot

/**
 * The view a hosted widget is drawn in, with the one thing a bare `AppWidgetHostView`
 * lacks for Luma: a long-press that *reaches the host*. A widget's own controls may be
 * clickable, which swallows a plain `OnLongClickListener` on the container, so the press
 * is detected in [onInterceptTouchEvent] — the way system launchers do it — and, once it
 * fires, the gesture is consumed so the widget does not also see a click.
 */
class HostedAppWidgetView(context: Context, private val onLongPress: () -> Unit) : AppWidgetHostView(context) {

    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var fired = false
    private val check: Runnable = Runnable {
        fired = true
        performLongClick()
    }

    init {
        setOnLongClickListener {
            onLongPress()
            true
        }
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x
                downY = ev.y
                fired = false
                postDelayed(check, ViewConfiguration.getLongPressTimeout().toLong())
            }

            MotionEvent.ACTION_MOVE -> if (hypot(ev.x - downX, ev.y - downY) > slop) removeCallbacks(check)

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                removeCallbacks(check)
                if (fired) {
                    // The long press happened: swallow the release so the widget gets a cancel, not a click.
                    fired = false
                    return true
                }
            }
        }
        return false
    }

    override fun cancelLongPress() {
        super.cancelLongPress()
        removeCallbacks(check)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(check)
        super.onDetachedFromWindow()
    }
}
