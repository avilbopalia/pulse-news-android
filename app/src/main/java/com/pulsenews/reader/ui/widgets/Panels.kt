package com.pulsenews.reader.ui.widgets

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.google.android.material.R as MaterialR
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.switchmaterial.SwitchMaterial
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.pulsenews.reader.R
import com.pulsenews.reader.util.colorAttr
import com.pulsenews.reader.util.dp
import com.pulsenews.reader.util.tint

/** Small builders shared by the Sources and Settings screens. */
object Panels {

    fun panel(context: Context): Pair<MaterialCardView, LinearLayout> {
        val card = MaterialCardView(context).apply {
            radius = context.dp(12f).toFloat()
            cardElevation = 0f
            setCardBackgroundColor(context.colorAttr(MaterialR.attr.colorSurfaceContainer))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { bottomMargin = context.dp(10f) }
        }
        val content = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(context.dp(12f), context.dp(12f), context.dp(12f), context.dp(12f))
        }
        card.addView(content)
        return card to content
    }

    fun title(context: Context, text: String, color: Int? = null): TextView =
        TextView(context).apply {
            this.text = text
            textSize = 13f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(color ?: context.colorAttr(MaterialR.attr.colorOnSurfaceVariant))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { bottomMargin = context.dp(6f) }
        }

    fun text(context: Context, text: String, size: Float = 14f, muted: Boolean = false): TextView =
        TextView(context).apply {
            this.text = text
            textSize = size
            setTextColor(
                context.colorAttr(
                    if (muted) MaterialR.attr.colorOnSurfaceVariant else MaterialR.attr.colorOnSurface
                )
            )
            setLineSpacing(context.dp(2f).toFloat(), 1f)
        }

    fun textButton(context: Context, label: String, onClick: () -> Unit): MaterialButton =
        MaterialButton(context, null, MaterialR.attr.borderlessButtonStyle).apply {
            text = label
            setOnClickListener { onClick() }
        }

    fun settingRow(
        context: Context,
        title: String,
        value: String,
        onClick: () -> Unit,
    ): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(context.dp(4f), context.dp(12f), context.dp(4f), context.dp(12f))
        isClickable = true
        isFocusable = true
        val outValue = android.util.TypedValue()
        context.theme.resolveAttribute(android.R.attr.selectableItemBackground, outValue, true)
        setBackgroundResource(outValue.resourceId)
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            addView(text(context, title, 15f))
            if (value.isNotBlank()) {
                addView(text(context, value, 12f, muted = true).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                    ).apply { topMargin = context.dp(2f) }
                })
            }
        })
        setOnClickListener { onClick() }
    }

    fun switchRow(
        context: Context,
        title: String,
        subtitle: String,
        checked: Boolean,
        onChange: (Boolean) -> Unit,
    ): Pair<LinearLayout, SwitchMaterial> {
        val switch = SwitchMaterial(context)
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(context.dp(4f), context.dp(8f), context.dp(4f), context.dp(8f))
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                addView(text(context, title, 15f))
                if (subtitle.isNotBlank()) {
                    addView(text(context, subtitle, 12f, muted = true).apply {
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                        ).apply { topMargin = context.dp(2f) }
                    })
                }
            })
            addView(switch)
            setOnClickListener { switch.toggle() }
        }
        switch.isChecked = checked
        switch.setOnCheckedChangeListener { _, isChecked -> onChange(isChecked) }
        return row to switch
    }

    fun inputRow(
        context: Context,
        hint: String,
        password: Boolean = false,
        uri: Boolean = false,
        onSubmit: (String) -> Unit,
    ): Triple<LinearLayout, TextInputLayout, EditText> {
        val inputLayout = TextInputLayout(context).apply {
            this.hint = hint
            boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
            if (password) endIconMode = TextInputLayout.END_ICON_PASSWORD_TOGGLE
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val edit = TextInputEditText(context).apply {
            textSize = 14f
            maxLines = 1
            inputType = when {
                password -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                uri -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
                else -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            }
        }
        inputLayout.addView(edit)
        val add = ImageButton(context).apply {
            setImageResource(R.drawable.ic_add)
            tint(context.colorAttr(MaterialR.attr.colorPrimary))
            setBackgroundResource(android.R.attr.selectableItemBackgroundBorderless.let {
                val tv = android.util.TypedValue()
                context.theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, tv, true)
                tv.resourceId
            })
            layoutParams = LinearLayout.LayoutParams(context.dp(44f), context.dp(44f))
            contentDescription = context.getString(R.string.cd_add)
            setOnClickListener { onSubmit(edit.text?.toString().orEmpty()) }
        }
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(inputLayout)
            addView(add)
        }
        edit.setOnEditorActionListener { _, _, _ ->
            onSubmit(edit.text?.toString().orEmpty())
            true
        }
        return Triple(row, inputLayout, edit)
    }
}

/** Seven-day reading sparkline used on the Sources screen. */
class ReadStatsView(context: Context) : View(context) {
    private var values: List<Int> = List(7) { 0 }
    private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = context.colorAttr(MaterialR.attr.colorPrimary)
    }

    init {
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, context.dp(36f)
        ).apply { topMargin = context.dp(10f) }
        contentDescription = context.getString(R.string.stats)
    }

    fun setValues(newValues: List<Int>) {
        val next = newValues.takeLast(7).let { if (it.size == 7) it else List(7 - it.size) { 0 } + it }
        if (next == values) return
        values = next
        invalidate()
    }

    override fun onDraw(canvas: android.graphics.Canvas) {
        super.onDraw(canvas)
        val maxValue = values.maxOrNull()?.coerceAtLeast(1) ?: 1
        val slot = width / 7f
        val barWidth = slot * 0.45f
        values.forEachIndexed { index, value ->
            val barHeight = if (value == 0) height * 0.05f else height * (value.toFloat() / maxValue)
            val left = index * slot + (slot - barWidth) / 2f
            paint.alpha = if (index == 6) 255 else 150
            canvas.drawRoundRect(
                left, height - barHeight, left + barWidth, height.toFloat(),
                barWidth / 3f, barWidth / 3f, paint,
            )
        }
    }
}
