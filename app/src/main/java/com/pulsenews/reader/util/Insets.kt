package com.pulsenews.reader.util

import android.view.View
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding

/** Resolved window insets used to keep edge-to-edge content clear of system bars and the keyboard. */
data class SystemInsets(
    val left: Int = 0,
    val top: Int = 0,
    val right: Int = 0,
    val bottom: Int = 0,
    val imeBottom: Int = 0,
) {
    val bottomIncludingIme: Int get() = maxOf(bottom, imeBottom)
}

/**
 * Delivers system-bar, display-cutout and IME insets without consuming them, so nested views and
 * dialogs can still react to their own insets.
 */
fun View.onSystemInsets(onInsets: (SystemInsets) -> Unit) {
    ViewCompat.setOnApplyWindowInsetsListener(this) { _, windowInsets ->
        val bars = windowInsets.getInsets(
            WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout(),
        )
        val ime = windowInsets.getInsets(WindowInsetsCompat.Type.ime())
        onInsets(
            SystemInsets(
                left = bars.left,
                top = bars.top,
                right = bars.right,
                bottom = bars.bottom,
                imeBottom = ime.bottom,
            )
        )
        windowInsets
    }
    ViewCompat.requestApplyInsets(this)
}

/**
 * Applies system-bar/cutout insets to a fixed-height top bar, keeps the scroll viewport above the
 * IME by adjusting its bottom margin, and pads inner content for navigation bars when the IME is
 * closed. All layout mutations are skipped when the target value did not change.
 */
fun View.applyTopBarAndContentInsets(bar: View, scroll: View, content: View) {
    val barHeight = bar.layoutParams.height
    val barLeft = bar.paddingLeft
    val barTop = bar.paddingTop
    val barRight = bar.paddingRight
    val scrollBottomMargin = (scroll.layoutParams as ViewGroup.MarginLayoutParams).bottomMargin
    val contentLeft = content.paddingLeft
    val contentRight = content.paddingRight
    val contentBottom = content.paddingBottom
    onSystemInsets { insets ->
        val nextBarHeight = barHeight + insets.top
        if (bar.layoutParams.height != nextBarHeight) {
            bar.updateLayoutParams { height = nextBarHeight }
        }
        val nextBarLeft = barLeft + insets.left
        val nextBarTop = barTop + insets.top
        val nextBarRight = barRight + insets.right
        if (bar.paddingLeft != nextBarLeft || bar.paddingTop != nextBarTop || bar.paddingRight != nextBarRight) {
            bar.updatePadding(left = nextBarLeft, top = nextBarTop, right = nextBarRight)
        }

        val nextScrollBottom = scrollBottomMargin + insets.imeBottom
        if ((scroll.layoutParams as ViewGroup.MarginLayoutParams).bottomMargin != nextScrollBottom) {
            scroll.updateLayoutParams<ViewGroup.MarginLayoutParams> { bottomMargin = nextScrollBottom }
        }

        val nextContentLeft = contentLeft + insets.left
        val nextContentRight = contentRight + insets.right
        val nextContentBottom = contentBottom + insets.bottom
        if (content.paddingLeft != nextContentLeft || content.paddingRight != nextContentRight ||
            content.paddingBottom != nextContentBottom
        ) {
            content.updatePadding(
                left = nextContentLeft,
                right = nextContentRight,
                bottom = nextContentBottom,
            )
        }
    }
}
