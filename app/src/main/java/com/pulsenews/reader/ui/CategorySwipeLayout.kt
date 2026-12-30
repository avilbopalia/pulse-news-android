package com.pulsenews.reader.ui

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.FrameLayout
import kotlin.math.abs

/**
 * Intercepts horizontal swipes that start on allowed areas (screen edges or the header/chips)
 * and reports the swipe direction. Story-row swipes in the middle of the feed are left alone.
 */
class CategorySwipeLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : FrameLayout(context, attrs, defStyleAttr) {
    /** Returns true when a touch at this local position may start a category swipe. */
    var canStartSwipe: ((Float, Float) -> Boolean)? = null

    /** Called with +1 for a left swipe (next page) and -1 for a right swipe (previous page). */
    var onSwipe: ((Int) -> Unit)? = null

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val triggerDistance = 72f * resources.displayMetrics.density
    private var tracking = false
    private var swiping = false
    private var downX = 0f
    private var downY = 0f

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                tracking = canStartSwipe?.invoke(ev.x, ev.y) == true
                swiping = false
                downX = ev.x
                downY = ev.y
            }
            MotionEvent.ACTION_MOVE -> {
                if (ev.pointerCount > 1) {
                    tracking = false
                    swiping = false
                    return false
                }
                if (tracking && !swiping) {
                    val dx = ev.x - downX
                    val dy = ev.y - downY
                    if (abs(dx) > touchSlop && abs(dx) > abs(dy)) {
                        swiping = true
                        return true
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> reset()
        }
        return false
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_MOVE -> if (swiping) return true
            MotionEvent.ACTION_UP -> {
                if (swiping) {
                    val dx = ev.x - downX
                    reset()
                    if (abs(dx) >= triggerDistance) {
                        onSwipe?.invoke(if (dx < 0f) 1 else -1)
                    }
                } else {
                    reset()
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                reset()
                return true
            }
        }
        return swiping || super.onTouchEvent(ev)
    }

    private fun reset() {
        tracking = false
        swiping = false
    }

    companion object {
        /**
         * Horizontal drags inside the chip strip belong to HorizontalScrollView so it can fling
         * freely. Page-to-page category swipes start on the top action bar or narrow screen edges.
         */
        fun canStartPageSwipe(
            x: Float,
            y: Float,
            rootWidth: Int,
            edgePx: Int,
            chipStripTop: Float,
        ): Boolean = x <= edgePx || x >= rootWidth - edgePx || y < chipStripTop
    }
}
