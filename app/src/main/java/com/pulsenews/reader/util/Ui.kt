package com.pulsenews.reader.util

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.widget.ImageView
import androidx.annotation.AttrRes
import androidx.annotation.ColorInt
import androidx.core.content.ContextCompat
import kotlin.math.roundToInt

fun Context.dp(value: Float): Int =
    (value * resources.displayMetrics.density).roundToInt()

@ColorInt
fun Context.colorAttr(@AttrRes attr: Int, @ColorInt fallback: Int = Color.BLACK): Int {
    val tv = TypedValue()
    return if (theme.resolveAttribute(attr, tv, true)) {
        if (tv.resourceId != 0) ContextCompat.getColor(this, tv.resourceId) else tv.data
    } else fallback
}

fun withAlpha(@ColorInt color: Int, alpha: Int): Int =
    Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))

fun roundedDrawable(@ColorInt color: Int, radiusPx: Float, strokeColor: Int? = null, strokeWidth: Int = 0): GradientDrawable =
    GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = radiusPx
        setColor(color)
        if (strokeColor != null && strokeWidth > 0) setStroke(strokeWidth, strokeColor)
    }

fun circleDrawable(@ColorInt color: Int): GradientDrawable =
    GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(color)
    }

fun placeholderDrawable(@ColorInt tint: Int, radiusPx: Float): GradientDrawable =
    GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(withAlpha(tint, 70), withAlpha(tint, 18))).apply {
        cornerRadius = radiusPx
    }

fun ImageView.tint(@ColorInt color: Int) {
    imageTintList = ColorStateList.valueOf(color)
}

fun readerTypeface(font: String): Typeface = when (font) {
    "serif" -> Typeface.SERIF
    "mono" -> Typeface.MONOSPACE
    else -> Typeface.SANS_SERIF
}
