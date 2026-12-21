package com.pulsenews.reader.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.View
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.R as MaterialR
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.switchmaterial.SwitchMaterial
import com.pulsenews.reader.R
import com.pulsenews.reader.data.NewsSource
import com.pulsenews.reader.data.NewsSources
import com.pulsenews.reader.data.readIdentityIds
import com.pulsenews.reader.databinding.ActivitySourcesBinding
import com.pulsenews.reader.ui.widgets.FlowLayout
import com.pulsenews.reader.ui.widgets.Panels
import com.pulsenews.reader.ui.widgets.ReadStatsView
import com.pulsenews.reader.util.circleDrawable
import com.pulsenews.reader.util.colorAttr
import com.pulsenews.reader.util.dp
import com.pulsenews.reader.util.formatClock
import com.pulsenews.reader.util.isValidFeedUrl
import com.pulsenews.reader.util.roundedDrawable
import com.pulsenews.reader.util.tint
import com.pulsenews.reader.util.todayKey
import com.pulsenews.reader.util.withAlpha
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class SourcesActivity : BaseActivity() {
    private lateinit var binding: ActivitySourcesBinding

    private data class SourceViews(
        val source: NewsSource,
        val name: TextView,
        val host: TextView,
        val dot: View,
        val star: ImageButton,
        val toggle: SwitchMaterial,
    )

    private val sourceViews = mutableListOf<SourceViews>()
    private val sectionCounts = mutableMapOf<String, TextView>()
    private var updating = false
    private var updatePosted = false
    private var mutesSignature = ""
    private var watchesSignature = ""
    private var customSignature = ""

    private lateinit var statsLine: TextView
    private lateinit var todayLine: TextView
    private lateinit var chart: ReadStatsView
    private lateinit var muteChips: FlowLayout
    private lateinit var watchChips: FlowLayout
    private lateinit var customList: LinearLayout
    private lateinit var customTitle: TextView
    private lateinit var unreadButton: MaterialButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySourcesBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.sourcesBack.setOnClickListener { finish() }
        binding.sourcesSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        buildStats()
        buildFilters()
        buildCustomFeeds()
        buildSources()
        buildReadActions()
        observeFlows()
    }

    override fun onResume() {
        super.onResume()
        updateAll()
    }

    private fun addPanel(build: (LinearLayout) -> Unit) {
        val (card, content) = Panels.panel(this)
        build(content)
        binding.sourcesContent.addView(card)
    }

    private fun buildStats() = addPanel { content ->
        statsLine = Panels.text(this, "", 13f, muted = true)
        todayLine = Panels.text(this, "", 13f, muted = true).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(4f) }
        }
        chart = ReadStatsView(this)
        content.addView(statsLine)
        content.addView(todayLine)
        content.addView(chart)
    }

    private fun buildFilters() = addPanel { content ->
        content.addView(Panels.title(this, getString(R.string.mutes_title)))
        content.addView(Panels.text(this, getString(R.string.mute_hint), 12f, muted = true).apply {
            setPadding(0, 0, 0, dp(8f))
        })
        var muteEditRef: android.widget.EditText? = null
        val (muteRow, _, muteEdit) = Panels.inputRow(this, getString(R.string.mute_ph)) { value ->
            graph.settings.addMute(value)
            muteEditRef?.text?.clear()
        }
        muteEditRef = muteEdit
        content.addView(muteRow)
        muteChips = FlowLayout(this).apply {
            horizontalSpacing = dp(6f)
            verticalSpacing = dp(6f)
            setPadding(0, dp(8f), 0, dp(4f))
        }
        content.addView(muteChips)
        val (muffleRow, _) = Panels.switchRow(
            this, getString(R.string.muffle_muted), "", graph.settings.muffleMuted.value,
        ) { graph.settings.setMuffleMuted(it) }
        content.addView(muffleRow)

        content.addView(Panels.text(this, getString(R.string.watch_hint), 12f, muted = true).apply {
            setPadding(0, dp(10f), 0, dp(8f))
        })
        var watchEditRef: android.widget.EditText? = null
        val (watchRow, _, watchEdit) = Panels.inputRow(this, getString(R.string.watch_ph)) { value ->
            graph.settings.addWatch(value)
            watchEditRef?.text?.clear()
            ensureNotificationPermission()
        }
        watchEditRef = watchEdit
        content.addView(watchRow)
        watchChips = FlowLayout(this).apply {
            horizontalSpacing = dp(6f)
            verticalSpacing = dp(6f)
            setPadding(0, dp(8f), 0, 0)
        }
        content.addView(watchChips)
    }

    private fun buildCustomFeeds() = addPanel { content ->
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            customTitle = Panels.title(this@SourcesActivity, "")
            addView(customTitle, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(Panels.textButton(this@SourcesActivity, getString(R.string.export_opml)) { exportOpml() })
        }
        content.addView(header)
        var feedEditRef: android.widget.EditText? = null
        val (row, _, edit) = Panels.inputRow(this, getString(R.string.custom_ph), uri = true) { value ->
            val url = value.trim()
            when {
                !isValidFeedUrl(url) -> Toast.makeText(this, R.string.invalid_url, Toast.LENGTH_SHORT).show()
                graph.settings.customFeeds.value.contains(url) ->
                    Toast.makeText(this, R.string.duplicate_feed, Toast.LENGTH_SHORT).show()
                graph.settings.customFeeds.value.size >= 3 ->
                    Toast.makeText(this, R.string.feed_limit, Toast.LENGTH_SHORT).show()
                else -> {
                    graph.settings.addCustomFeed(url)
                    feedEditRef?.text?.clear()
                    graph.repository.onSourcesChanged()
                }
            }
        }
        feedEditRef = edit
        content.addView(row)
        customList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(customList)
    }

    private fun buildSources() {
        NewsSources.CATEGORY_ORDER.forEach { cat ->
            val sources = NewsSources.ALL.filter { it.category == cat }
            if (sources.isEmpty()) return@forEach
            addPanel { content ->
                val header = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, 0, 0, dp(6f))
                    addView(View(this@SourcesActivity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(9f), dp(9f))
                        background = circleDrawable(categoryColor(this@SourcesActivity, cat))
                    })
                    addView(Panels.title(
                        this@SourcesActivity,
                        categoryLabel(this@SourcesActivity, cat).uppercase(),
                        categoryColor(this@SourcesActivity, cat),
                    ).apply {
                        setPadding(dp(8f), 0, 0, 0)
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    })
                    val count = Panels.text(this@SourcesActivity, "", 12f, muted = true)
                    sectionCounts[cat] = count
                    addView(count)
                }
                content.addView(header)
                sources.forEach { source -> content.addView(buildSourceRow(source)) }
            }
        }
    }

    private fun buildSourceRow(source: NewsSource): View {
        val dot = View(this).apply { layoutParams = LinearLayout.LayoutParams(dp(8f), dp(8f)) }
        val name = Panels.text(this, source.name, 14f)
        val host = Panels.text(this, source.host, 12f, muted = true)
        val star = ImageButton(this).apply {
            setImageResource(R.drawable.ic_star)
            layoutParams = LinearLayout.LayoutParams(dp(44f), dp(44f))
            setBackgroundResource(android.R.attr.selectableItemBackgroundBorderless.let {
                val tv = android.util.TypedValue()
                theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, tv, true)
                tv.resourceId
            })
            contentDescription = getString(R.string.cd_priority)
        }
        val toggle = SwitchMaterial(this)
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4f), dp(6f), dp(4f), dp(6f))
            addView(dot)
            addView(LinearLayout(this@SourcesActivity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(8f), 0, dp(4f), 0)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                addView(name)
                addView(host)
            })
            addView(star)
            addView(toggle)
            setOnClickListener { toggle.toggle() }
        }
        star.setOnClickListener {
            graph.settings.togglePriority(source.id)
            graph.repository.reorder()
        }
        toggle.setOnCheckedChangeListener { _, checked ->
            if (!updating) {
                graph.settings.setSourceEnabled(source.id, checked)
                graph.repository.onSourcesChanged()
            }
        }
        sourceViews.add(SourceViews(source, name, host, dot, star, toggle))
        return row
    }

    private fun buildReadActions() = addPanel { content ->
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        row.addView(Panels.textButton(this, getString(R.string.mark_all)) {
            graph.settings.markAllRead(graph.repository.snapshot.value.flatMap { it.readIdentityIds() })
            Toast.makeText(this, R.string.marked_read, Toast.LENGTH_SHORT).show()
        })
        row.addView(Panels.textButton(this, getString(R.string.clear_read)) {
            graph.settings.clearRead()
            Toast.makeText(this, R.string.cleared_read, Toast.LENGTH_SHORT).show()
        })
        unreadButton = Panels.textButton(this, getString(R.string.unread_only)) {
            graph.settings.setUnreadOnly(!graph.settings.unreadOnly.value)
        }
        row.addView(unreadButton)
        content.addView(row)
    }

    private fun observeFlows() {
        fun <T> observe(flow: StateFlow<T>) {
            lifecycleScope.launch {
                repeatOnLifecycle(Lifecycle.State.STARTED) { flow.collect { updateAll() } }
            }
        }
        observe(graph.settings.enabledSources)
        observe(graph.settings.srcPrio)
        observe(graph.settings.mutes)
        observe(graph.settings.watches)
        observe(graph.settings.customFeeds)
        observe(graph.settings.artFetches)
        observe(graph.settings.readStats)
        observe(graph.settings.unreadOnly)
        observe(graph.repository.health)
        observe(graph.repository.lastUpdated)
        observe(graph.repository.snapshot)
        observe(graph.repository.live)
    }

    private fun updateAll() {
        if (updatePosted) return
        updatePosted = true
        lifecycleScope.launch {
            updatePosted = false
            doUpdateAll()
        }
    }

    private fun doUpdateAll() {
        if (!::statsLine.isInitialized) return
        updating = true
        val settings = graph.settings
        val enabled = settings.enabledSources.value
        val health = graph.repository.health.value
        binding.sourcesCount.text = "${enabled.size}/${NewsSources.ALL.size}"
        sourceViews.forEach { views ->
            val isOn = enabled.contains(views.source.id)
            val h = health[views.source.id]
            views.toggle.isChecked = isOn
            views.name.setTypeface(Typeface.DEFAULT, if (isOn) Typeface.BOLD else Typeface.NORMAL)
            val failed = isOn && h != null && !h.ok
            views.host.text = views.source.host + when {
                failed && h?.code != 0 -> " · HTTP ${h?.code}"
                failed -> " · " + (h?.error ?: "error")
                else -> ""
            }
            views.host.setTextColor(
                if (failed) ContextCompat.getColor(this, R.color.brand_error)
                else colorAttr(MaterialR.attr.colorOnSurfaceVariant)
            )
            val dotColor = when {
                !isOn -> withAlpha(colorAttr(MaterialR.attr.colorOnSurfaceVariant), 70)
                h == null -> colorAttr(MaterialR.attr.colorOnSurfaceVariant)
                h.ok -> ContextCompat.getColor(this, R.color.meta_points)
                else -> ContextCompat.getColor(this, R.color.brand_error)
            }
            views.dot.background = circleDrawable(dotColor)
            val priority = settings.srcPrio.value.contains(views.source.id)
            views.star.tint(
                if (priority) colorAttr(MaterialR.attr.colorPrimary)
                else withAlpha(colorAttr(MaterialR.attr.colorOnSurface), 80)
            )
        }
        sectionCounts.forEach { (cat, view) ->
            val sources = NewsSources.ALL.filter { it.category == cat }
            view.text = "${sources.count { enabled.contains(it.id) }}/${sources.size}"
        }

        val mutes = settings.mutes.value
        val newMutesSignature = mutes.joinToString("|")
        if (newMutesSignature != mutesSignature) {
            mutesSignature = newMutesSignature
            rebuildChips(muteChips, mutes, "🔕") { settings.removeMute(it) }
        }
        val watches = settings.watches.value
        val newWatchesSignature = watches.joinToString("|")
        if (newWatchesSignature != watchesSignature) {
            watchesSignature = newWatchesSignature
            rebuildChips(watchChips, watches, "🔔") { settings.removeWatch(it) }
        }

        val custom = settings.customFeeds.value
        val newCustomSignature = custom.joinToString("|")
        if (newCustomSignature != customSignature) {
            customSignature = newCustomSignature
            customTitle.text = "${getString(R.string.custom_feeds)} (${custom.size}/3)"
            customList.removeAllViews()
            custom.forEach { url ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(4f), dp(2f), dp(4f), dp(2f))
                addView(Panels.text(this@SourcesActivity, url, 12f, muted = true).apply {
                    maxLines = 1
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
                addView(ImageButton(this@SourcesActivity).apply {
                    setImageResource(R.drawable.ic_close)
                    tint(colorAttr(MaterialR.attr.colorOnSurfaceVariant))
                    layoutParams = LinearLayout.LayoutParams(dp(36f), dp(36f))
                    contentDescription = getString(R.string.cd_remove)
                    setOnClickListener {
                        graph.settings.removeCustomFeed(url)
                        graph.repository.onSourcesChanged()
                    }
                })
            }
            customList.addView(row)
            }
        }

        val stories = graph.repository.snapshot.value.ifEmpty { graph.repository.live.value }
        statsLine.text = "${stories.size} ${getString(R.string.news)} · " +
            "${getString(R.string.updated)} ${formatClock(graph.repository.lastUpdated.value)} · " +
            "${settings.artFetches.value} ${getString(R.string.reads)}"
        val stats = settings.readStats.value
        todayLine.text = getString(R.string.today_reads, if (stats.day == todayKey()) stats.count else 0)
        chart.setValues(stats.hist)
        unreadButton.setTextColor(
            if (settings.unreadOnly.value) colorAttr(MaterialR.attr.colorPrimary)
            else colorAttr(MaterialR.attr.colorOnSurfaceVariant)
        )
        unreadButton.setTypeface(Typeface.DEFAULT, if (settings.unreadOnly.value) Typeface.BOLD else Typeface.NORMAL)
        updating = false
    }

    private fun rebuildChips(container: FlowLayout, words: List<String>, prefix: String, onRemove: (String) -> Unit) {
        container.removeAllViews()
        words.forEach { word ->
            val chip = Chip(ContextThemeWrapper(this, R.style.Widget_Pulse_Chip)).apply {
                text = "$prefix $word"
                isCloseIconVisible = true
                isChecked = false
                chipBackgroundColor = ColorStateList.valueOf(colorAttr(MaterialR.attr.colorPrimaryContainer))
                setTextColor(colorAttr(MaterialR.attr.colorOnPrimaryContainer))
                chipStrokeWidth = 0f
                setOnCloseIconClickListener { onRemove(word) }
                setOnClickListener { onRemove(word) }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
                )
            }
            container.addView(chip)
        }
    }

    private fun exportOpml() {
        val enabled = NewsSources.ALL.filter { graph.settings.enabledSources.value.contains(it.id) }
        fun escape(value: String): String = value
            .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
        val outlines = enabled.map { "<outline text=\"${escape(it.name)}\" htmlUrl=\"https://${it.host}\"/>" } +
            graph.settings.customFeeds.value.map { "<outline text=\"Custom\" xmlUrl=\"${escape(it)}\"/>" }
        val opml = "<opml version=\"2.0\"><body>${outlines.joinToString("")}</body></opml>"
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("OPML", opml))
        Toast.makeText(this, R.string.opml_copied, Toast.LENGTH_SHORT).show()
    }

    private fun ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 71)
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 71 && grantResults.firstOrNull() != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, R.string.notifications_disabled, Toast.LENGTH_LONG).show()
        }
    }
}
