package com.pulsenews.reader.ui

import android.app.Activity
import android.graphics.Typeface
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import com.google.android.material.R as MaterialR
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.pulsenews.reader.R
import com.pulsenews.reader.data.NewsSource
import com.pulsenews.reader.data.Story
import com.pulsenews.reader.util.colorAttr
import com.pulsenews.reader.util.dp

/** Long-press story action menu (save, filter, mark source read, disable source, share). */
class StoryActionMenu(private val activity: Activity) {

    class Actions(
        val onToggleSave: () -> Unit,
        val onFilterSource: () -> Unit,
        val onMarkSourceRead: () -> Unit,
        val onDisableSource: () -> Unit,
        val onShare: () -> Unit,
    )

    fun show(story: Story, saved: Boolean, source: NewsSource?, actions: Actions) {
        val mutedColor = activity.colorAttr(MaterialR.attr.colorOnSurfaceVariant)
        val accentColor = activity.colorAttr(MaterialR.attr.colorPrimary)
        val onSurface = activity.colorAttr(MaterialR.attr.colorOnSurface)
        var dialog: AlertDialog? = null
        val content = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            minimumWidth = activity.dp(280f)
            setPadding(0, activity.dp(8f), 0, activity.dp(6f))
        }
        content.addView(TextView(activity).apply {
            text = story.src
            textSize = 17f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(onSurface)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(activity.dp(20f), activity.dp(8f), activity.dp(20f), activity.dp(6f))
        })

        fun addAction(
            iconRes: Int,
            label: String,
            iconTint: Int = mutedColor,
            action: () -> Unit,
        ) {
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(activity.dp(20f), 0, activity.dp(20f), 0)
                isClickable = true
                isFocusable = true
                val out = android.util.TypedValue()
                activity.theme.resolveAttribute(android.R.attr.selectableItemBackground, out, true)
                setBackgroundResource(out.resourceId)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    activity.dp(50f),
                )
                setOnClickListener {
                    dialog?.dismiss()
                    action()
                }
            }
            row.addView(ImageView(activity).apply {
                setImageResource(iconRes)
                setColorFilter(iconTint)
                layoutParams = LinearLayout.LayoutParams(activity.dp(22f), activity.dp(22f))
            })
            row.addView(TextView(activity).apply {
                text = label
                textSize = 15f
                setTextColor(onSurface)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    .apply { marginStart = activity.dp(14f) }
            })
            content.addView(row)
        }

        addAction(
            if (saved) R.drawable.ic_bookmark_off else R.drawable.ic_bookmark,
            activity.getString(if (saved) R.string.unsave_story else R.string.save_story),
            if (saved) accentColor else mutedColor,
            actions.onToggleSave,
        )
        addAction(R.drawable.ic_source, activity.getString(R.string.more_from, story.src), action = actions.onFilterSource)
        addAction(R.drawable.ic_done_all, activity.getString(R.string.mark_source_read), action = actions.onMarkSourceRead)
        if (source != null) {
            addAction(
                R.drawable.ic_visibility_off,
                activity.getString(R.string.disable_source, source.name),
                action = actions.onDisableSource,
            )
        }
        addAction(R.drawable.ic_share, activity.getString(R.string.share), action = actions.onShare)

        dialog = MaterialAlertDialogBuilder(activity)
            .setView(content)
            .show()
    }
}
