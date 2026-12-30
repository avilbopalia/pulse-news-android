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
    private var structureSignature = ""
    private var lastSelectedCategoryKey: String? = null
    private var unreadOnlyValue = false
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

    private data class ChipSpec(
        val key: String,
        val text: String,
        val checked: Boolean,
        val closable: Boolean = false,
        val onClick: () -> Unit,
    )

    fun update(state: UiState) {
        unreadOnlyValue = state.unreadOnly
        val specs = buildSpecs(state)
        val nextStructure = specs.joinToString("|") { it.key }
        val selectedCategoryKey = "cat:${state.category}"
        val selectionChanged = selectedCategoryKey != lastSelectedCategoryKey
        val structureChanged = nextStructure != structureSignature
        val previousScrollX = scroll.scrollX
        val hadStructure = structureSignature.isNotEmpty()

        if (structureChanged) {
            container.removeAllViews()
            specs.forEach { spec ->
                container.addView(createChip(spec).apply { tag = spec.key })
            }
            structureSignature = nextStructure
            scroll.post {
                scroll.scrollTo(previousScrollX, 0)
                if (selectionChanged || !hadStructure) {
                    revealIfNeeded(selectedCategoryKey, animate = hadStructure)
                }
            }
        } else {
            specs.forEachIndexed { index, spec ->
                val chip = container.getChildAt(index) as? Chip ?: return@forEachIndexed
                if (chip.text.toString() != spec.text) chip.text = spec.text
                if (chip.isChecked != spec.checked) chip.isChecked = spec.checked
            }
            if (selectionChanged) {
                scroll.post { revealIfNeeded(selectedCategoryKey, animate = true) }
            }
        }
        lastSelectedCategoryKey = selectedCategoryKey
    }

    private fun buildSpecs(state: UiState): List<ChipSpec> = buildList {
        if (state.srcFilter.isNotEmpty()) {
            add(
                ChipSpec(
                    key = "filter",
                    text = state.srcFilterName.ifBlank { state.srcFilter },
                    checked = true,
                    onClick = onClearSourceFilter,
                    closable = true,
                )
            )
        }
        fun category(key: String, label: Int, selected: Boolean) {
            add(ChipSpec(key = "cat:$key", text = context.getString(label), checked = selected, onClick = { onCategory(key) }))
        }
        category("all", R.string.all, state.category == "all")
        category("unread", R.string.unread, state.category == "unread")
        if (state.category != "unread" && state.category != "saved") {
            add(
                ChipSpec(
                    key = "unreadOnly",
                    text = context.getString(R.string.unread_only),
                    checked = state.unreadOnly,
                    onClick = { onUnreadOnly(!unreadOnlyValue) },
                )
            )
        }
        if (state.hasPriority) category("priority", R.string.prio_chip, state.category == "priority")
        state.categories.forEach { cat ->
            val label = categoryLabel(context, cat)
            add(ChipSpec(key = "cat:$cat", text = label, checked = state.category == cat, onClick = { onCategory(cat) }))
        }
    }

    private fun createChip(spec: ChipSpec): Chip =
        if (spec.closable) filterChip(spec.text, spec.onClick) else categoryChip(spec.text, spec.checked, spec.onClick)

    private fun revealIfNeeded(key: String, animate: Boolean) {
        val chip = (0 until container.childCount)
            .map { container.getChildAt(it) }
            .filterIsInstance<Chip>()
            .firstOrNull { it.tag == key } ?: return
        val padding = context.dp(8f)
        val viewLeft = scroll.scrollX
        val viewRight = viewLeft + scroll.width
        val left = chip.left - padding
        val right = chip.right + padding
        val target = when {
            left < viewLeft -> left.coerceAtLeast(0)
            right > viewRight -> (right - scroll.width).coerceAtLeast(0)
            else -> viewLeft
        }
        if (target != viewLeft) {
            if (animate) scroll.smoothScrollTo(target, 0) else scroll.scrollTo(target, 0)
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
