package com.pulsenews.reader.ui

import android.content.Context
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import com.google.android.material.switchmaterial.SwitchMaterial
import com.pulsenews.reader.R
import com.pulsenews.reader.data.FeedHealth
import com.pulsenews.reader.data.NewsSource
import com.pulsenews.reader.ui.widgets.Panels
import com.pulsenews.reader.util.circleDrawable
import com.pulsenews.reader.util.dp
import com.pulsenews.reader.util.tint
import com.pulsenews.reader.util.withAlpha

/** Builds and incrementally updates one outlet row on the Sources screen. */
class SourceRowController(
    private val context: Context,
    val source: NewsSource,
    onToggleEnabled: (Boolean) -> Unit,
    onTogglePriority: () -> Unit,
) {
    data class Colors(
        val muted: Int,
        val onSurface: Int,
        val primary: Int,
        val error: Int,
        val ok: Int,
        val disabledDot: Int,
        val starOff: Int,
    )

    val view: View
    private val name: TextView
    private val host: TextView
    private val dot: View
    private val star: ImageButton
    private val toggle: SwitchMaterial
    private var lastEnabled: Boolean? = null
    private var lastHealthKey: String? = null
    private var lastPriority: Boolean? = null
    private var bindingState = false

    init {
        dot = View(context).apply { layoutParams = LinearLayout.LayoutParams(context.dp(8f), context.dp(8f)) }
        name = Panels.text(context, source.name, 14f)
        host = Panels.text(context, source.host, 12f, muted = true)
        star = ImageButton(context).apply {
            setImageResource(R.drawable.ic_star)
            layoutParams = LinearLayout.LayoutParams(context.dp(44f), context.dp(44f))
            val out = TypedValue()
            context.theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, out, true)
            setBackgroundResource(out.resourceId)
            contentDescription = context.getString(R.string.cd_priority)
            setOnClickListener { onTogglePriority() }
        }
        toggle = SwitchMaterial(context)
        view = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(context.dp(4f), context.dp(6f), context.dp(4f), context.dp(6f))
            addView(dot)
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(context.dp(8f), 0, context.dp(4f), 0)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                addView(name)
                addView(host)
            })
            addView(star)
            addView(toggle)
            setOnClickListener { toggle.toggle() }
        }
        toggle.setOnCheckedChangeListener { _, checked ->
            if (!bindingState) onToggleEnabled(checked)
        }
    }

    fun bind(enabled: Boolean, health: FeedHealth?, priority: Boolean, colors: Colors) {
        bindingState = true
        try {
            val failed = enabled && health != null && !health.ok
            val healthKey = "$enabled|${health?.ok}|${health?.code}|${health?.error}"
            if (lastEnabled != enabled) {
                lastEnabled = enabled
                toggle.isChecked = enabled
                name.setTypeface(Typeface.DEFAULT, if (enabled) Typeface.BOLD else Typeface.NORMAL)
            }
            if (lastHealthKey != healthKey) {
                lastHealthKey = healthKey
                host.text = source.host + when {
                    failed && health?.code != 0 -> " · HTTP ${health?.code}"
                    failed -> " · " + (health?.error ?: "error")
                    else -> ""
                }
                host.setTextColor(if (failed) colors.error else colors.muted)
                val dotColor = when {
                    !enabled -> colors.disabledDot
                    health == null -> colors.muted
                    health.ok -> colors.ok
                    else -> colors.error
                }
                dot.background = circleDrawable(dotColor)
            }
            if (lastPriority != priority) {
                lastPriority = priority
                star.tint(if (priority) colors.primary else colors.starOff)
            }
        } finally {
            bindingState = false
        }
    }

    companion object {
        fun colors(muted: Int, onSurface: Int, primary: Int, error: Int, ok: Int) =
            Colors(
                muted = muted,
                onSurface = onSurface,
                primary = primary,
                error = error,
                ok = ok,
                disabledDot = withAlpha(muted, 70),
                starOff = withAlpha(onSurface, 80),
            )
    }
}
