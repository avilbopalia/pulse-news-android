package com.pulsenews.reader.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.view.ContextThemeWrapper
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import com.google.android.material.R as MaterialR
import com.google.android.material.chip.Chip
import com.pulsenews.reader.R
import com.pulsenews.reader.util.colorAttr
import com.pulsenews.reader.util.dp

/** Builds and updates the category/filter chips while preserving stable selection behavior. */
class FeedChipController(
    private val context: Context,
    private val scroll: HorizontalScrollView,
    private val container: LinearLayout,
    private val onCategory: (String) -> Unit,
    private val onUnreadOnly: (Boolean) -> Unit,
    private val onClearSourceFilter: () -> Unit,
) {
    private var signature = ""
    private val chipStates = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
    private val backgroundTint by lazy {
        ColorStateList(
            chipStates,
            intArrayOf(
                context.colorAttr(MaterialR.attr.colorPrimaryContainer),
                context.colorAttr(MaterialR.attr.colorSurface),
            ),
        )
    }
    private val textTint by lazy {
        ColorStateList(
            chipStates,
            intArrayOf(
                context.colorAttr(MaterialR.attr.colorOnPrimaryContainer),
                context.colorAttr(MaterialR.attr.colorOnSurfaceVariant),
            ),
        )
    }
    private val strokeTint by lazy {
        ColorStateList(
            chipStates,
            intArrayOf(Color.TRANSPARENT, context.colorAttr(MaterialR.attr.colorOutlineVariant)),
        )
    }

    fun update(state: UiState) {
        val nextSignature = listOf(
            state.category, state.categories.joinToString(","), state.srcFilter,
            state.srcFilterName, state.unreadOnly, state.hasPriority,
        ).joinToString("|")
        if (nextSignature == signature) return
        signature = nextSignature
        container.removeAllViews()
        var selectedChip: View? = null
        fun addCategory(text: String, selected: Boolean, onClick: () -> Unit) {
            val chip = categoryChip(text, selected, onClick)
            if (selected) selectedChip = chip
            container.addView(chip)
        }
        if (state.srcFilter.isNotEmpty()) {
            container.addView(filterChip(state.srcFilterName.ifBlank { state.srcFilter }) {
                onClearSourceFilter()
            })
        }
        addCategory(context.getString(R.string.all), state.category == "all") { onCategory("all") }
        addCategory(context.getString(R.string.unread), state.category == "unread") { onCategory("unread") }
        if (state.category != "unread" && state.category != "saved") {
            container.addView(categoryChip(context.getString(R.string.unread_only), state.unreadOnly) {
                onUnreadOnly(!state.unreadOnly)
            })
        }
        if (state.hasPriority) {
            addCategory(context.getString(R.string.prio_chip), state.category == "priority") {
                onCategory("priority")
            }
        }
        state.categories.forEach { cat ->
            addCategory(categoryLabel(context, cat), state.category == cat) { onCategory(cat) }
        }
        selectedChip?.let { chip ->
            container.post {
                val target = (chip.left - (scroll.width - chip.width) / 2).coerceAtLeast(0)
                scroll.smoothScrollTo(target, 0)
            }
        }
    }

    private fun categoryChip(text: String, selected: Boolean, onClick: () -> Unit): Chip {
        val chip = Chip(ContextThemeWrapper(context, R.style.Widget_Pulse_Chip))
        chip.text = text
        chip.isCheckable = true
        chip.isChecked = selected
        styleChip(chip)
        chip.setOnClickListener { onClick() }
        return chip
    }

    private fun filterChip(text: String, onClose: () -> Unit): Chip {
        val chip = Chip(ContextThemeWrapper(context, R.style.Widget_Pulse_Chip))
        chip.text = text
        chip.isChecked = true
        chip.isCloseIconVisible = true
        styleChip(chip)
        chip.setOnCloseIconClickListener { onClose() }
        chip.setOnClickListener { onClose() }
        return chip
    }

    private fun styleChip(chip: Chip) {
        chip.chipBackgroundColor = backgroundTint
        chip.setTextColor(textTint)
        chip.chipStrokeColor = strokeTint
        chip.chipStrokeWidth = context.dp(1f).toFloat()
        chip.isCheckedIconVisible = false
        chip.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { marginEnd = context.dp(6f) }
    }
}
