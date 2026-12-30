package com.pulsenews.reader.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.google.android.material.R as MaterialR
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.imageview.ShapeableImageView
import com.google.android.material.snackbar.Snackbar
import com.pulsenews.reader.R
import com.pulsenews.reader.data.ArticleBlock
import com.pulsenews.reader.data.ArticleBlockType
import com.pulsenews.reader.data.CachedArticle
import com.pulsenews.reader.data.Highlight
import com.pulsenews.reader.data.Story
import com.pulsenews.reader.data.StoryJson
import com.pulsenews.reader.databinding.ActivityReaderBinding
import com.pulsenews.reader.databinding.BottomSheetReaderBinding
import com.pulsenews.reader.util.Diagnostics
import com.pulsenews.reader.util.colorAttr
import com.pulsenews.reader.util.dp
import com.pulsenews.reader.util.ellipsize
import com.pulsenews.reader.util.hostOf
import com.pulsenews.reader.util.isWebUrl
import com.pulsenews.reader.util.onSystemInsets
import com.pulsenews.reader.util.readerTypeface
import com.pulsenews.reader.util.roundedDrawable
import com.pulsenews.reader.util.timeAgo
import com.pulsenews.reader.util.tint
import com.pulsenews.reader.util.upgradeHttps
import com.pulsenews.reader.util.withAlpha
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.max
import kotlin.math.roundToInt

class ReaderActivity : BaseActivity() {
    private lateinit var binding: ActivityReaderBinding
    private lateinit var story: Story
    private var queue: List<Story> = emptyList()
    private var queueIndex = 0

    private var article: CachedArticle? = null
    private var truncated = false
    private var highlights: MutableMap<Int, Highlight> = mutableMapOf()
    private var loadJob: Job? = null

    private var readerBg = 0
    private var readerFg = 0
    private var readerMuted = 0
    private var insetLeft = 0
    private var insetRight = 0
    private var insetBottom = 0
    private val einkBroInstalled by lazy { checkEinkBro() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityReaderBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val storyJson = intent.getStringExtra(EXTRA_STORY)
        val parsedStory = try {
            storyJson?.let { StoryJson.fromJson(org.json.JSONObject(it)) }
        } catch (e: Exception) {
            Diagnostics.warn("Reader", "discarding malformed story intent", e)
            null
        }
        story = parsedStory ?: run { finish(); return }
        queue = resolveQueue(story, pendingQueue)
        queueIndex = queue.indexOfFirst { candidate ->
            candidate.id == story.id || candidate.url == story.url ||
                candidate.cluster.any { it.id == story.id }
        }.coerceAtLeast(0)

        setupEdgeToEdge()
        applyReaderTheme()
        setupBar()
        renderStory()
    }

    private fun setupEdgeToEdge() {
        val topBar = binding.readerBar
        val topHeight = topBar.layoutParams.height
        val topLeft = topBar.paddingLeft
        val topTop = topBar.paddingTop
        val topRight = topBar.paddingRight
        binding.readerRoot.onSystemInsets { insets ->
            insetLeft = insets.left
            insetRight = insets.right
            insetBottom = insets.bottomIncludingIme
            val nextTopHeight = topHeight + insets.top
            if (topBar.layoutParams.height != nextTopHeight) {
                topBar.updateLayoutParams { height = nextTopHeight }
            }
            val nextLeft = topLeft + insets.left
            val nextTop = topTop + insets.top
            val nextRight = topRight + insets.right
            if (topBar.paddingLeft != nextLeft || topBar.paddingTop != nextTop || topBar.paddingRight != nextRight) {
                topBar.updatePadding(left = nextLeft, top = nextTop, right = nextRight)
            }
            applyReaderContentPadding()
        }
    }

    private fun applyReaderContentPadding() {
        if (!::binding.isInitialized) return
        val horizontal = max(0, (resources.displayMetrics.widthPixels - dp(680f)) / 2)
        val left = horizontal + dp(16f) + insetLeft
        val top = dp(8f)
        val right = horizontal + dp(16f) + insetRight
        val bottom = dp(32f) + insetBottom
        val content = binding.readerContent
        if (content.paddingLeft != left || content.paddingTop != top ||
            content.paddingRight != right || content.paddingBottom != bottom
        ) {
            content.setPadding(left, top, right, bottom)
        }
    }

    private fun setupBar() {
        binding.readerBack.setOnClickListener { finish() }
        binding.readerShare.setOnClickListener { shareStory() }
        binding.readerSave.setOnClickListener { toggleSave() }
        binding.readerOptions.setOnClickListener { showReaderOptions() }
        binding.readerOpenOriginal.setOnClickListener { openLink(story.url) }
        binding.readerCopyNotes.setOnClickListener { copyNotes() }
        binding.readerNextCard.setOnClickListener { openNext() }
        binding.readerLeadImage.setOnClickListener { openLink(story.thumb) }
    }

    private fun applyReaderTheme() {
        when (graph.settings.readerTheme.value) {
            "paper" -> {
                readerBg = ContextCompat.getColor(this, R.color.reader_paper_bg)
                readerFg = ContextCompat.getColor(this, R.color.reader_paper_fg)
                readerMuted = ContextCompat.getColor(this, R.color.reader_paper_muted)
            }
            "oled" -> {
                readerBg = ContextCompat.getColor(this, R.color.reader_oled_bg)
                readerFg = ContextCompat.getColor(this, R.color.reader_oled_fg)
                readerMuted = ContextCompat.getColor(this, R.color.reader_oled_muted)
            }
            else -> {
                readerBg = colorAttr(android.R.attr.colorBackground)
                readerFg = colorAttr(MaterialR.attr.colorOnSurface)
                readerMuted = colorAttr(MaterialR.attr.colorOnSurfaceVariant)
            }
        }
        binding.readerRoot.setBackgroundColor(readerBg)
        binding.readerBar.setBackgroundColor(readerBg)
        binding.readerTitle.setTextColor(readerFg)
        binding.readerMeta.setTextColor(readerMuted)
        binding.readerMins.setTextColor(readerMuted)
        binding.readerStatus.setTextColor(readerMuted)
        binding.readerSummary.setTextColor(readerMuted)
        binding.readerContinued.setTextColor(readerMuted)
        binding.readerNextTitle.setTextColor(readerFg)
        listOf(binding.readerBack, binding.readerOptions, binding.readerShare).forEach {
            it.tint(withAlpha(readerFg, 220))
        }
        updateSaveButton()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            @Suppress("DEPRECATION")
            window.statusBarColor = readerBg
            @Suppress("DEPRECATION")
            window.navigationBarColor = readerBg
        }
        val light = Color.red(readerBg) * 0.299 + Color.green(readerBg) * 0.587 +
            Color.blue(readerBg) * 0.114 > 150
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = light
            isAppearanceLightNavigationBars = light
        }

        applyReaderContentPadding()
        binding.readerTitle.typeface = readerTypeface(graph.settings.readerFont.value)
        binding.readerTitle.textSize = bodySize() + 5f
    }

    private fun bodySize(): Float = when (graph.settings.fontSize.value) {
        0 -> 14f
        2 -> 20f
        else -> 17f
    }

    private fun renderStory() {
        binding.readerMeta.text = "${story.src} · ${categoryLabel(this, story.cat)} · ${timeAgo(this, story.time)}"
        binding.readerTitle.text = story.title
        binding.readerTitle.typeface = readerTypeface(graph.settings.readerFont.value)
        binding.readerTitle.textSize = bodySize() + 5f
        binding.readerPoints.text = if (story.pts > 0) "▲ ${story.pts}" else ""
        updateSaveButton()
        renderClusterChips()
        renderNextCard()
        binding.readerVideos.removeAllViews()
        // Show the feed thumbnail immediately; it stays when the extracted article has no image.
        updateLeadImage(emptyList())
        loadArticle()
    }

    private fun updateLeadImage(blocks: List<ArticleBlock>) {
        val url = story.thumb.trim()
        val hasArticleImage = blocks.any {
            it.type == ArticleBlockType.IMAGE && it.imageUrl.isNotBlank()
        }
        val show = url.isNotBlank() && !hasArticleImage
        if (show) {
            binding.readerLeadImage.visibility = View.VISIBLE
            if (binding.readerLeadImage.tag != url) {
                binding.readerLeadImage.tag = url
                Glide.with(binding.readerLeadImage)
                    .load(upgradeHttps(url))
                    .centerCrop()
                    .into(binding.readerLeadImage)
            }
        } else {
            binding.readerLeadImage.visibility = View.GONE
            if (binding.readerLeadImage.tag != null) {
                binding.readerLeadImage.tag = null
                Glide.with(binding.readerLeadImage).clear(binding.readerLeadImage)
                binding.readerLeadImage.setImageDrawable(null)
            }
        }
    }

    private fun updateSaveButton() {
        if (!::binding.isInitialized) return
        val saved = graph.settings.isSaved(story.id)
        binding.readerSave.setImageResource(if (saved) R.drawable.ic_bookmark else R.drawable.ic_bookmark_off)
        binding.readerSave.tint(if (saved) colorAttr(MaterialR.attr.colorPrimary) else withAlpha(readerFg, 220))
        binding.readerSave.contentDescription =
            getString(if (saved) R.string.cd_bookmarked else R.string.cd_bookmark)
    }

    private fun renderClusterChips() {
        val cluster = story.cluster
        binding.clusterScroll.visibility = if (cluster.size > 1) View.VISIBLE else View.GONE
        binding.clusterChips.removeAllViews()
        if (cluster.size <= 1) return
        cluster.forEach { member ->
            val chip = TextView(this).apply {
                text = member.src
                textSize = 12f
                maxLines = 1
                val selected = member.id == story.id
                setTextColor(if (selected) colorAttr(MaterialR.attr.colorOnPrimaryContainer) else readerFg)
                background = roundedDrawable(
                    if (selected) colorAttr(MaterialR.attr.colorPrimaryContainer) else withAlpha(readerFg, 18),
                    dp(8f).toFloat(),
                )
                setPadding(dp(10f), dp(5f), dp(10f), dp(5f))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { marginEnd = dp(6f) }
                setOnClickListener {
                    if (member.id != story.id) {
                        story = member.copy(cluster = cluster)
                        binding.readerScroll.smoothScrollTo(0, 0)
                        renderStory()
                    }
                }
            }
            binding.clusterChips.addView(chip)
        }
    }

    private fun renderNextCard() {
        val next = queue.getOrNull(queueIndex + 1)
        binding.readerNextCard.visibility = if (next == null) View.GONE else View.VISIBLE
        if (next != null) binding.readerNextTitle.text = next.title
    }

    private fun openNext() {
        val next = queue.getOrNull(queueIndex + 1) ?: return
        queueIndex++
        story = next
        binding.readerScroll.smoothScrollTo(0, 0)
        renderStory()
    }

    private fun loadArticle() {
        loadJob?.cancel()
        article = null
        truncated = false
        binding.readerStatus.text = getString(R.string.loading_article)
        binding.readerStatus.visibility = View.VISIBLE
        binding.readerSummary.visibility = View.GONE
        binding.readerBlocks.removeAllViews()
        binding.readerMins.text = ""
        binding.readerContinued.visibility = View.GONE
        binding.readerCopyNotes.visibility = View.GONE
        loadJob = lifecycleScope.launch {
            highlights = withContext(Dispatchers.IO) { graph.db.getHighlights(story.id) }.toMutableMap()
            val cached = withContext(Dispatchers.IO) { graph.db.getArticle(story.id) }
            if (cached != null && (cached.url == story.url || story.url.isBlank())) {
                article = cached
                showArticle(cached)
                graph.settings.recordArticleRead(story.id)
                return@launch
            }
            try {
                val extraction = withTimeoutOrNull(45_000L) { graph.extractor.extract(story.url) }
                if (extraction == null || extraction.blocks.isEmpty()) {
                    showFailure()
                    return@launch
                }
                val fresh = CachedArticle(
                    id = story.id,
                    url = story.url,
                    title = story.title,
                    blocks = extraction.blocks,
                    fetchedAt = System.currentTimeMillis(),
                )
                article = fresh
                truncated = extraction.truncated
                withContext(Dispatchers.IO) {
                    graph.db.putArticle(fresh, graph.settings.saved.value.mapTo(HashSet()) { it.id })
                }
                graph.settings.incArtFetches()
                graph.settings.recordArticleRead(story.id)
                showArticle(fresh)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                Diagnostics.warn("Reader", "article load failed", e)
                showFailure()
            }
        }
    }

    private fun showFailure() {
        binding.readerStatus.text = getString(R.string.article_failed)
        binding.readerStatus.visibility = View.VISIBLE
        binding.readerSummary.visibility = if (story.summary.isBlank()) View.GONE else View.VISIBLE
        binding.readerSummary.text = story.summary
        binding.readerMins.text = ""
        updateLeadImage(emptyList())
        updateCopyNotes()
    }

    private fun showArticle(cached: CachedArticle) {
        truncated = truncated || cached.blocks.size >= 48
        binding.readerStatus.visibility = View.GONE
        binding.readerSummary.visibility = View.GONE
        updateLeadImage(cached.blocks)
        val words = cached.plainText.split(WHITESPACE_RE).count { it.isNotBlank() }
        binding.readerMins.text = if (words > 0) "${max(1, (words / 200.0).roundToInt())} ${getString(R.string.min_read)}" else ""
        binding.readerContinued.visibility = if (truncated) View.VISIBLE else View.GONE
        renderBlocks()
        renderVideos(cached.plainText)
        updateCopyNotes()
    }

    private fun updateCopyNotes() {
        binding.readerCopyNotes.visibility = if (highlights.isEmpty()) View.GONE else View.VISIBLE
        binding.readerCopyNotes.setTextColor(colorAttr(MaterialR.attr.colorPrimary))
    }

    private fun renderBlocks() {
        val container = binding.readerBlocks
        container.removeAllViews()
        val blocks = article?.blocks.orEmpty()
        val font = readerTypeface(graph.settings.readerFont.value)
        val highlightColor = ContextCompat.getColor(this, R.color.highlight_bg)
        blocks.forEachIndexed { index, block ->
            if (block.type == ArticleBlockType.IMAGE) {
                val wrapper = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                    ).apply { topMargin = dp(8f); bottomMargin = dp(8f) }
                }
                val image = ShapeableImageView(this).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, dp(220f)
                    )
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    background = roundedDrawable(withAlpha(readerFg, 12), dp(8f).toFloat())
                    contentDescription = block.caption.ifBlank { getString(R.string.cd_story_image) }
                    shapeAppearanceModel = shapeAppearanceModel.toBuilder()
                        .setAllCornerSizes(dp(8f).toFloat()).build()
                    setOnClickListener { openLink(block.imageUrl) }
                }
                Glide.with(image).load(block.imageUrl).fitCenter().into(image)
                wrapper.addView(image)
                if (block.caption.isNotBlank()) {
                    wrapper.addView(TextView(this).apply {
                        text = block.caption
                        textSize = 12f
                        maxLines = 2
                        setTextColor(readerMuted)
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                        ).apply { topMargin = dp(4f) }
                    })
                }
                container.addView(wrapper)
                return@forEachIndexed
            }

            val highlight = highlights[index]
            val textView = TextView(this).apply {
                text = block.text
                textSize = when (block.type) {
                    ArticleBlockType.CODE -> 13f
                    else -> bodySize()
                }
                typeface = when (block.type) {
                    ArticleBlockType.CODE -> Typeface.MONOSPACE
                    else -> font
                }
                setTextColor(if (block.type == ArticleBlockType.QUOTE) readerMuted else readerFg)
                when (block.type) {
                    ArticleBlockType.HEADING -> setTypeface(typeface, Typeface.BOLD)
                    ArticleBlockType.QUOTE -> setTypeface(typeface, Typeface.ITALIC)
                    else -> setTypeface(typeface, Typeface.NORMAL)
                }
                setLineSpacing(dp(3f).toFloat(), 1f)
                val highlighted = highlight != null && highlight.text == block.text
                val backgroundColor = when {
                    highlighted -> highlightColor
                    block.type == ArticleBlockType.CODE -> withAlpha(readerFg, 16)
                    block.type == ArticleBlockType.QUOTE -> withAlpha(readerMuted, 22)
                    else -> Color.TRANSPARENT
                }
                if (backgroundColor != Color.TRANSPARENT) {
                    background = roundedDrawable(backgroundColor, dp(6f).toFloat())
                    setPadding(dp(8f), dp(6f), dp(8f), dp(6f))
                } else {
                    setPadding(0, 0, 0, 0)
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { bottomMargin = dp(14f) }
                setOnLongClickListener {
                    showHighlightDialog(index, block.text)
                    true
                }
            }
            container.addView(textView)
            if (highlight != null && highlight.note.isNotBlank()) {
                container.addView(TextView(this).apply {
                    text = "✎ ${highlight.note}"
                    textSize = 12f
                    setTextColor(colorAttr(MaterialR.attr.colorPrimary))
                    setPadding(dp(8f), 0, dp(8f), 0)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                    ).apply { bottomMargin = dp(12f) }
                })
            }
        }
    }

    private fun renderVideos(content: String) {
        binding.readerVideos.removeAllViews()
        val urls = VIDEO_URL_RE.findAll(content).map { it.value }.distinct().take(2).toList()
        urls.forEach { url ->
            binding.readerVideos.addView(TextView(this).apply {
                text = "▶ ${hostOf(url)} ↗"
                textSize = 14f
                setTextColor(colorAttr(MaterialR.attr.colorPrimary))
                setPadding(dp(6f), dp(6f), dp(6f), dp(6f))
                setOnClickListener { openLink(url) }
            })
        }
    }

    private fun showHighlightDialog(index: Int, text: String) {
        val existing = highlights[index]
        val input = EditText(this).apply {
            hint = getString(R.string.add_note)
            setText(existing?.note.orEmpty())
            setSelection(this.text.length)
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or
                android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
            maxLines = 3
        }
        val wrapper = FrameLayout(this).apply {
            setPadding(dp(20f), dp(8f), dp(20f), 0)
            addView(input)
        }
        val builder = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.note_title)
            .setMessage(ellipsize(text, 220))
            .setView(wrapper)
            .setPositiveButton(R.string.save) { _, _ ->
                val highlight = Highlight(story.id, index, text, input.text.toString().trim(), System.currentTimeMillis())
                highlights[index] = highlight
                lifecycleScope.launch(Dispatchers.IO) { graph.db.putHighlight(highlight) }
                renderBlocks()
                updateCopyNotes()
                Toast.makeText(this, R.string.highlight_saved, Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(R.string.cancel, null)
        if (existing != null) {
            builder.setNeutralButton(R.string.remove) { _, _ ->
                highlights.remove(index)
                lifecycleScope.launch(Dispatchers.IO) { graph.db.deleteHighlight(story.id, index) }
                renderBlocks()
                updateCopyNotes()
                Toast.makeText(this, R.string.highlight_removed, Toast.LENGTH_SHORT).show()
            }
        }
        builder.show()
    }

    private fun copyNotes() {
        if (highlights.isEmpty()) return
        val text = buildString {
            append(story.title)
            append("\n\n")
            highlights.toSortedMap().forEach { (_, highlight) ->
                append("> ").append(highlight.text)
                if (highlight.note.isNotBlank()) append("\nNote: ").append(highlight.note)
                append("\n\n")
            }
        }.trim()
        copyToClipboard("highlights", text)
        Toast.makeText(this, R.string.notes_copied, Toast.LENGTH_SHORT).show()
    }

    private fun toggleSave() {
        val before = graph.settings.saved.value
        val nowSaved = graph.settings.toggleSaved(story)
        updateSaveButton()
        Snackbar.make(
            binding.readerRoot,
            getString(if (nowSaved) R.string.saved_story else R.string.removed),
            Snackbar.LENGTH_LONG,
        ).setAction(R.string.undo) {
            graph.settings.restoreSaved(before)
            updateSaveButton()
        }.show()
    }

    private fun shareStory() {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "${story.title}\n${story.url}")
            putExtra(Intent.EXTRA_SUBJECT, story.title)
        }
        startActivity(Intent.createChooser(intent, getString(R.string.share_story)))
    }

    private fun openLink(url: String) {
        // Only open http(s) links from feed/article content; never arbitrary URI schemes.
        if (!isWebUrl(url)) return
        try {
            if (einkBroInstalled && url.startsWith("https://")) {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("einkbro://" + url.substring(8))))
            } else {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }
        } catch (first: Exception) {
            Diagnostics.warn("Reader", "external link open failed, retrying browser", first)
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            } catch (second: Exception) {
                Diagnostics.warn("Reader", "external link open failed", second)
                Toast.makeText(this, url, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun checkEinkBro(): Boolean = try {
        packageManager.getPackageInfo("info.plateaukao.einkbro", 0)
        true
    } catch (_: Exception) {
        false
    }

    private fun copyToClipboard(label: String, text: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    private fun showReaderOptions() {
        val dialog = BottomSheetDialog(this)
        val sheet = BottomSheetReaderBinding.inflate(layoutInflater)
        dialog.setContentView(sheet.root)
        when (graph.settings.fontSize.value) {
            0 -> sheet.groupSize.check(R.id.size_s)
            2 -> sheet.groupSize.check(R.id.size_l)
            else -> sheet.groupSize.check(R.id.size_m)
        }
        when (graph.settings.readerFont.value) {
            "serif" -> sheet.groupFont.check(R.id.font_serif)
            "mono" -> sheet.groupFont.check(R.id.font_mono)
            else -> sheet.groupFont.check(R.id.font_sans)
        }
        when (graph.settings.readerTheme.value) {
            "paper" -> sheet.groupTheme.check(R.id.theme_paper)
            "oled" -> sheet.groupTheme.check(R.id.theme_oled)
            else -> sheet.groupTheme.check(R.id.theme_auto)
        }
        sheet.groupSize.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            graph.settings.setFontSize(
                when (checkedId) {
                    R.id.size_s -> 0
                    R.id.size_l -> 2
                    else -> 1
                }
            )
            applyReaderTheme()
            renderBlocks()
        }
        sheet.groupFont.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            graph.settings.setReaderFont(
                when (checkedId) {
                    R.id.font_serif -> "serif"
                    R.id.font_mono -> "mono"
                    else -> "sans"
                }
            )
            applyReaderTheme()
            renderBlocks()
        }
        sheet.groupTheme.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            graph.settings.setReaderTheme(
                when (checkedId) {
                    R.id.theme_paper -> "paper"
                    R.id.theme_oled -> "oled"
                    else -> "auto"
                }
            )
            applyReaderTheme()
            renderBlocks()
        }
        dialog.show()
    }

    companion object {
        private const val EXTRA_STORY = "story"
        private val WHITESPACE_RE = Regex("\\s+")
        private val VIDEO_URL_RE = Regex("(https?://(?:www\\.)?(?:youtube\\.com|youtu\\.be|vimeo\\.com)[^\\s)\\]>\"]+)")

        // The reading queue lives in memory, never in the Intent: with paginated windows of
        // hundreds of stories (each carrying its cluster), serializing it into the Intent
        // exceeds the ~1 MB Binder limit and startActivity throws TransactionTooLargeException.
        // After process death the holder is empty and resolveQueue falls back to the one story.
        @Volatile private var pendingQueue: List<Story> = emptyList()

        fun createIntent(context: Context, story: Story, queue: List<Story>): Intent {
            pendingQueue = queue
            return Intent(context, ReaderActivity::class.java).apply {
                putExtra(EXTRA_STORY, StoryJson.toJson(story, includeCluster = true).toString())
            }
        }

        /** The in-memory queue if it contains [story] (directly or as a cluster member). */
        fun resolveQueue(story: Story, pending: List<Story>): List<Story> =
            if (pending.any { candidate ->
                    candidate.id == story.id || candidate.url == story.url ||
                        candidate.cluster.any { it.id == story.id }
                }) {
                pending
            } else {
                listOf(story)
            }
    }
}
