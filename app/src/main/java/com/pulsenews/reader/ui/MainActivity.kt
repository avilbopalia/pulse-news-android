package com.pulsenews.reader.ui

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.os.TransactionTooLargeException
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.view.inputmethod.InputMethodManager
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.DefaultItemAnimator
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.R as MaterialR
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.pulsenews.reader.R
import com.pulsenews.reader.data.NewsSources
import com.pulsenews.reader.data.Story
import com.pulsenews.reader.databinding.ActivityMainBinding
import com.pulsenews.reader.util.Diagnostics
import com.pulsenews.reader.util.colorAttr
import com.pulsenews.reader.util.dp
import com.pulsenews.reader.util.onSystemInsets
import com.pulsenews.reader.util.timeAgo
import kotlinx.coroutines.launch

class MainActivity : BaseActivity(), FeedListener {
    private lateinit var binding: ActivityMainBinding
    private val vm: MainViewModel by viewModels()
    private lateinit var adapter: FeedAdapter
    private var layoutMode = ""
    private var wasSearchOpen = false
    private var pendingApply = false
    private var manualRefreshPending = false
    private var manualRefreshBaseline = 0L
    private var scrollAfterCommit = false
    private val autoReadIds = LinkedHashSet<String>()
    private val autoReadTracker = AutoReadTracker()
    private val pullUpController by lazy {
        FeedPullUpController(
            thresholdPx = dp(64f).toFloat(),
            onProgress = ::showPullMarkReadHint,
            onMarkRemaining = ::markRemainingRead,
        )
    }
    private val storyActionMenu by lazy { StoryActionMenu(this) }
    private var refreshAnimator: ObjectAnimator? = null
    private val accentColor by lazy { colorAttr(MaterialR.attr.colorPrimary) }
    private val mutedColor by lazy { colorAttr(MaterialR.attr.colorOnSurfaceVariant) }
    private val accentTint by lazy { ColorStateList.valueOf(accentColor) }
    private val mutedTint by lazy { ColorStateList.valueOf(mutedColor) }
    private val chipController by lazy {
        FeedChipController(
            context = this,
            scroll = binding.chipScroll,
            container = binding.chipContainer,
            onCategory = { vm.setCategory(it) },
            onUnreadOnly = { vm.setUnreadOnly(it) },
            onClearSourceFilter = { vm.clearSourceFilter() },
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        adapter = FeedAdapter(this)
        binding.feedList.adapter = adapter
        // Instant content changes (read grey-out), short slide-up for removals in unread view.
        binding.feedList.itemAnimator = DefaultItemAnimator().apply {
            supportsChangeAnimations = false
            changeDuration = 0L
            removeDuration = 100L
            addDuration = 100L
            moveDuration = 180L
        }
        binding.feedList.setHasFixedSize(false)
        binding.swipeRefresh.setColorSchemeColors(colorAttr(MaterialR.attr.colorPrimary))
        binding.swipeRefresh.setOnRefreshListener {
            // No native spinner anywhere: the rotating top-bar icon is the only indicator.
            binding.swipeRefresh.isRefreshing = false
            refreshFromUi()
        }
        attachSwipeActions()
        attachAutoReadOnScroll()
        attachPullUpMarkRead()
        setupCategorySwipe()
        setupEdgeToEdge()
        setupButtons()
        setupSearch()
        setupBackHandler()

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                vm.ui.collect { render(it) }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (graph.repository.hasStaleSources() && !graph.repository.refreshing.value) {
            graph.repository.refresh(manual = false)
        }
    }

    override fun onPause() {
        pullUpController.cancel()
        flushAutoRead()
        refreshAnimator?.cancel()
        if (::binding.isInitialized) binding.btnRefresh.rotation = 0f
        super.onPause()
    }

    override fun onDestroy() {
        refreshAnimator?.cancel()
        refreshAnimator = null
        super.onDestroy()
    }

    private fun setupEdgeToEdge() {
        val topBar = binding.topBar
        val topHeight = topBar.layoutParams.height
        val topLeft = topBar.paddingLeft
        val topTop = topBar.paddingTop
        val topRight = topBar.paddingRight
        val chipLeft = binding.chipScroll.paddingLeft
        val chipRight = binding.chipScroll.paddingRight
        val feedLeft = binding.feedList.paddingLeft
        val feedRight = binding.feedList.paddingRight
        val feedBottom = binding.feedList.paddingBottom
        val hintBottom = (binding.pullMarkReadHint.layoutParams as ViewGroup.MarginLayoutParams).bottomMargin
        binding.root.onSystemInsets { insets ->
            val nextTopHeight = topHeight + insets.top
            if (topBar.layoutParams.height != nextTopHeight) {
                topBar.updateLayoutParams { height = nextTopHeight }
            }
            val nextTopLeft = topLeft + insets.left
            val nextTopTop = topTop + insets.top
            val nextTopRight = topRight + insets.right
            if (topBar.paddingLeft != nextTopLeft || topBar.paddingTop != nextTopTop || topBar.paddingRight != nextTopRight) {
                topBar.updatePadding(left = nextTopLeft, top = nextTopTop, right = nextTopRight)
            }
            val nextChipLeft = chipLeft + insets.left
            val nextChipRight = chipRight + insets.right
            if (binding.chipScroll.paddingLeft != nextChipLeft || binding.chipScroll.paddingRight != nextChipRight) {
                binding.chipScroll.updatePadding(left = nextChipLeft, right = nextChipRight)
            }
            val nextFeedLeft = feedLeft + insets.left
            val nextFeedRight = feedRight + insets.right
            val nextFeedBottom = feedBottom + insets.bottomIncludingIme
            if (binding.feedList.paddingLeft != nextFeedLeft || binding.feedList.paddingRight != nextFeedRight ||
                binding.feedList.paddingBottom != nextFeedBottom
            ) {
                binding.feedList.updatePadding(left = nextFeedLeft, right = nextFeedRight, bottom = nextFeedBottom)
            }
            val nextHintBottom = hintBottom + insets.bottomIncludingIme
            if ((binding.pullMarkReadHint.layoutParams as ViewGroup.MarginLayoutParams).bottomMargin != nextHintBottom) {
                binding.pullMarkReadHint.updateLayoutParams<ViewGroup.MarginLayoutParams> {
                    bottomMargin = nextHintBottom
                }
            }
        }
    }

    private fun setupCategorySwipe() {
        val edge = dp(20f)
        binding.categorySwipeLayout.canStartSwipe = { x, y ->
            val root = binding.categorySwipeLayout
            CategorySwipeLayout.canStartPageSwipe(
                x = x,
                y = y,
                rootWidth = root.width,
                edgePx = edge,
                chipStripTop = binding.chipScroll.top.toFloat(),
            )
        }
        binding.categorySwipeLayout.onSwipe = { direction -> vm.swipeCategory(direction) }
    }

    private fun setupButtons() {
        binding.btnSearch.setOnClickListener { vm.openSearch() }
        binding.btnCloseSearch.setOnClickListener { vm.closeSearch() }
        binding.btnClearQuery.setOnClickListener { vm.setQuery("") }
        binding.btnSort.setOnClickListener { vm.toggleSort() }
        binding.btnRefresh.setOnClickListener { refreshFromUi() }
        binding.btnMarkAll.setOnClickListener { markCurrentPageRead() }
        binding.btnSaved.setOnClickListener { vm.toggleSavedTab() }
        binding.btnSources.setOnClickListener {
            startActivity(Intent(this, SourcesActivity::class.java))
        }
        binding.btnLayout.setOnClickListener { showLayoutMenu() }
        binding.btnMore.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
    }

    private fun setupSearch() {
        binding.searchInput.doAfterTextChanged { editable ->
            val text = editable?.toString().orEmpty()
            if (text != vm.ui.value.query) vm.setQuery(text)
        }
    }

    private fun setupBackHandler() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (vm.ui.value.searchOpen) {
                    vm.closeSearch()
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
    }

    private fun render(state: UiState) {
        binding.normalBar.visibility = if (state.searchOpen) View.GONE else View.VISIBLE
        binding.searchBar.visibility = if (state.searchOpen) View.VISIBLE else View.GONE
        if (binding.searchInput.text.toString() != state.query) {
            binding.searchInput.setText(state.query)
            binding.searchInput.setSelection(state.query.length)
        }
        binding.btnClearQuery.visibility = if (state.query.isEmpty()) View.GONE else View.VISIBLE
        handleSearchFocus(state.searchOpen)

        binding.btnSort.setImageResource(if (state.sort == "hot") R.drawable.ic_fire else R.drawable.ic_clock)
        binding.btnLayout.setImageResource(layoutIcon(state.layout))
        binding.btnMarkAll.isEnabled = state.hasUnreadOnPage
        binding.btnMarkAll.alpha = if (state.hasUnreadOnPage) 1f else 0.38f
        binding.btnSaved.setImageResource(
            if (state.category == "saved") R.drawable.ic_bookmark else R.drawable.ic_bookmark_off
        )
        binding.btnSaved.imageTintList = if (state.category == "saved") accentTint else mutedTint
        binding.savedBadge.visibility = if (state.savedCount > 0) View.VISIBLE else View.GONE
        binding.savedBadge.text = if (state.savedCount > 99) "99+" else state.savedCount.toString()

        chipController.update(state)
        updateLayoutManager(state.layout)
        // Keep pull-to-refresh usable, but let the top bar own the visible status so a long
        // refresh never blocks the whole feed with a large spinner. The refresh icon and the
        // story count share one slot (never both), so the fixed-width top bar cannot overflow.
        binding.swipeRefresh.isRefreshing = false
        when {
            state.refreshing -> {
                binding.btnRefresh.visibility = View.VISIBLE
                binding.btnRefresh.isEnabled = false
                binding.storyCount.visibility = View.GONE
                binding.storyCount.isFocusable = false
                binding.storyCount.isClickable = false
                binding.storyCount.setOnClickListener(null)
            }
            state.news.isEmpty() -> {
                // The body already shows the specific empty/error message; keep the refresh
                // affordance itself instead of a misleading count.
                binding.btnRefresh.visibility = View.VISIBLE
                binding.btnRefresh.isEnabled = true
                binding.storyCount.visibility = View.GONE
                binding.storyCount.isFocusable = false
                binding.storyCount.isClickable = false
                binding.storyCount.setOnClickListener(null)
            }
            else -> {
                binding.btnRefresh.visibility = View.GONE
                binding.storyCount.visibility = View.VISIBLE
                val countText = resources.getQuantityString(
                    R.plurals.stories_count, state.totalNews, state.totalNews,
                )
                // Full label only where it fits; small screens and large font scales get the
                // bare number (the full text remains the content description).
                val wideBar = resources.configuration.screenWidthDp >= 400 &&
                    resources.configuration.fontScale < 1.15f
                binding.storyCount.text = if (wideBar) countText else state.totalNews.toString()
                binding.storyCount.contentDescription =
                    getString(R.string.cd_story_count_refresh, countText)
                binding.storyCount.isEnabled = true
                binding.storyCount.isFocusable = true
                binding.storyCount.isClickable = true
                binding.storyCount.setOnClickListener { refreshFromUi() }
            }
        }
        setRefreshIconRotating(state.refreshing)

        // Background refreshes apply immediately and bring the newest stories into view at the top.
        val applyingPending = state.pendingNew
        if (applyingPending && !pendingApply) {
            pendingApply = true
            vm.applyPending()
        } else if (!applyingPending && pendingApply) {
            pendingApply = false
            scrollAfterCommit = true
        }
        // Manual refresh and pull-to-refresh always return to the top once the new list is ready.
        val refreshCompleted = state.refreshUpdatedAt != manualRefreshBaseline
        val noSources = graph.settings.enabledSources.value.isEmpty() &&
            graph.settings.customFeeds.value.isEmpty()
        if (manualRefreshPending && !state.refreshing && !graph.repository.refreshing.value &&
            (refreshCompleted || noSources)
        ) {
            manualRefreshPending = false
            scrollAfterCommit = true
        }
        val rows = FeedRows.build(if (applyingPending) state.copy(pendingNew = false) else state)
        if (scrollAfterCommit) {
            scrollAfterCommit = false
            adapter.submitList(rows) { scrollFeedToTop() }
        } else {
            adapter.submitList(rows)
        }
    }

    private fun refreshFromUi() {
        manualRefreshPending = true
        manualRefreshBaseline = vm.ui.value.refreshUpdatedAt
        scrollFeedToTop()
        vm.refreshManual()
    }

    private fun scrollFeedToTop() {
        binding.feedList.stopScroll()
        (binding.feedList.layoutManager as? LinearLayoutManager)?.scrollToPositionWithOffset(0, 0)
    }

    /** Rotates the top-bar refresh icon only while a refresh runs; resets when it stops. */
    private fun setRefreshIconRotating(rotating: Boolean) {
        if (!rotating || !ValueAnimator.areAnimatorsEnabled()) {
            refreshAnimator?.cancel()
            refreshAnimator = null
            binding.btnRefresh.rotation = 0f
            return
        }
        val animator = refreshAnimator ?: ObjectAnimator.ofFloat(
            binding.btnRefresh, View.ROTATION, 0f, 360f,
        ).apply {
            duration = 800L
            repeatCount = ObjectAnimator.INFINITE
            repeatMode = ObjectAnimator.RESTART
            interpolator = LinearInterpolator()
        }.also { refreshAnimator = it }
        if (!animator.isRunning) animator.start()
    }

    private fun handleSearchFocus(open: Boolean) {
        if (open == wasSearchOpen) return
        wasSearchOpen = open
        val imm = ContextCompat.getSystemService(this, InputMethodManager::class.java)
        if (open) {
            binding.searchInput.requestFocus()
            binding.searchInput.postDelayed({
                imm?.showSoftInput(binding.searchInput, InputMethodManager.SHOW_IMPLICIT)
            }, 100)
        } else {
            imm?.hideSoftInputFromWindow(binding.searchInput.windowToken, 0)
            binding.searchInput.clearFocus()
        }
    }

    private fun updateLayoutManager(layout: Int) {
        val wide = resources.configuration.screenWidthDp > 600
        val grid = layout == 1 || (wide && layout != 2)
        val mode = "$layout-$grid"
        if (mode == layoutMode) return
        layoutMode = mode
        binding.feedList.layoutManager = if (grid) {
            GridLayoutManager(this, 2).apply {
                spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
                    override fun getSpanSize(position: Int): Int {
                        if (position >= adapter.itemCount) return 1
                        return if (FeedRows.isFullSpan(adapter.rowAt(position))) 2 else 1
                    }
                }
            }
        } else {
            LinearLayoutManager(this)
        }
    }

    private fun attachSwipeActions() {
        val helper = ItemTouchHelper(object : ItemTouchHelper.SimpleCallback(
            0, ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT
        ) {
            override fun onMove(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder,
            ): Boolean = false

            override fun getMovementFlags(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
            ): Int {
                val holder = viewHolder as? FeedAdapter.StoryVH ?: return 0
                if (holder.bound?.muted == true) return 0
                return makeMovementFlags(0, ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT)
            }

            override fun getSwipeThreshold(viewHolder: RecyclerView.ViewHolder): Float = 0.28f

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
                val holder = viewHolder as? FeedAdapter.StoryVH ?: return
                val story = holder.bound ?: return
                val state = vm.ui.value
                val removing = if (direction == ItemTouchHelper.RIGHT) {
                    SwipeRules.removesOnReadSwipe(state.category, state.unreadOnly)
                } else {
                    SwipeRules.removesOnSaveSwipe(
                        state.category,
                        state.savedIds.contains(story.id),
                    )
                }
                if (removing) {
                    // Hide the row and let the following rows slide up once ListAdapter removes it.
                    viewHolder.itemView.visibility = View.INVISIBLE
                } else {
                    // Keep the card in place: snap it back and rebind so read/saved styling updates.
                    viewHolder.itemView.visibility = View.VISIBLE
                    viewHolder.itemView.translationX = 0f
                    viewHolder.itemView.translationY = 0f
                    val position = viewHolder.bindingAdapterPosition
                    if (position != RecyclerView.NO_POSITION) adapter.notifyItemChanged(position)
                }
                if (direction == ItemTouchHelper.LEFT) {
                    onToggleSave(story)
                } else {
                    vm.toggleRead(story)
                }
            }
        })
        helper.attachToRecyclerView(binding.feedList)
    }

    /**
     * Feedly-style auto-read in every category and layout. Only the first visible position is
     * queried while scrolling; ids are batched and persisted once when scrolling becomes idle.
     */
    private fun attachAutoReadOnScroll() {
        binding.feedList.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                val manager = recyclerView.layoutManager as? LinearLayoutManager ?: return
                val first = manager.findFirstVisibleItemPosition()
                val enabled = graph.settings.autoReadOnScroll.value
                autoReadIds.addAll(
                    autoReadTracker.update(adapter.currentList, first, forward = enabled && dy > 0)
                )
                if (dy > 0) {
                    val last = manager.findLastVisibleItemPosition()
                    if (last != RecyclerView.NO_POSITION && last >= adapter.itemCount - 6) {
                        vm.loadMore()
                    }
                }
            }

            override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                if (newState == RecyclerView.SCROLL_STATE_IDLE) flushAutoRead()
            }
        })
    }

    private fun flushAutoRead() {
        if (autoReadIds.isEmpty()) return
        graph.settings.markAllRead(autoReadIds)
        autoReadIds.clear()
    }

    /** Pulling up past the end of the feed marks every remaining unread story read. */
    private fun attachPullUpMarkRead() {
        binding.pullMarkReadHint.compoundDrawableTintList = accentTint
        binding.feedList.touchObserver = { event ->
            pullUpController.onTouch(
                event = event,
                atBottom = !binding.feedList.canScrollVertically(1),
                canMark = hasUnreadStories(),
            )
        }
    }

    private fun hasUnreadStories(): Boolean = vm.ui.value.hasUnreadOnPage

    private fun showPullMarkReadHint(progress: Float, ready: Boolean) {
        if (!::binding.isInitialized) return
        val hint = binding.pullMarkReadHint
        if (progress <= 0f) {
            hint.visibility = View.GONE
            return
        }
        hint.visibility = View.VISIBLE
        hint.text = getString(
            if (ready) R.string.release_mark_read else R.string.pull_mark_read
        )
        hint.alpha = 0.35f + 0.65f * progress
        hint.translationY = dp(12f) * (1f - progress)
    }

    private fun markRemainingRead() {
        // Include IDs already queued by scroll auto-read so Undo restores them too.
        val pending = autoReadIds.toList()
        autoReadIds.clear()
        val marked = vm.markAllVisibleRead(pending)
        if (marked.isEmpty()) return
        Snackbar.make(
            binding.root,
            R.string.marked_remaining_read,
            Snackbar.LENGTH_LONG,
        ).setAction(R.string.undo) { vm.restoreUnread(marked) }.show()
    }

    // ---------- FeedListener ----------
    override fun onOpen(story: Story) {
        val current = vm.ui.value.news
        val queue = if (current.any { it.id == story.id }) current else listOf(story) + current
        try {
            startActivity(ReaderActivity.createIntent(this, story, queue))
        } catch (e: TransactionTooLargeException) {
            // Belt and braces: the queue is in-memory now, but never let an oversized
            // payload keep the user from opening the story.
            Diagnostics.warn("Feed", "story intent too large; opening single story", e)
            startActivity(ReaderActivity.createIntent(this, story, listOf(story)))
        }
    }

    override fun onLongPress(story: Story, anchor: View) {
        val saved = vm.ui.value.savedIds.contains(story.id)
        val source = NewsSources.BY_ID[story.srcId]
        storyActionMenu.show(
            story = story,
            saved = saved,
            source = source,
            actions = StoryActionMenu.Actions(
                onToggleSave = { onToggleSave(story) },
                onFilterSource = { vm.setSourceFilter(story.srcId, story.src) },
                onMarkSourceRead = { markSourceRead(story) },
                onDisableSource = { source?.let { disableSource(it.id, it.name) } },
                onShare = { onShare(story) },
            ),
        )
    }

    private fun markCurrentPageRead() {
        val marked = vm.markCurrentPageRead()
        if (marked.isEmpty()) {
            Snackbar.make(
                binding.root,
                getString(R.string.page_already_read),
                Snackbar.LENGTH_SHORT,
            ).show()
            return
        }
        Snackbar.make(
            binding.root,
            getString(R.string.page_marked_read),
            Snackbar.LENGTH_LONG,
        ).setAction(R.string.undo) { vm.restoreUnread(marked) }.show()
    }

    private fun markSourceRead(story: Story) {
        val marked = vm.markSourceRead(story.srcId, story.src)
        if (marked.isEmpty()) {
            Snackbar.make(
                binding.root,
                getString(R.string.source_already_read, story.src),
                Snackbar.LENGTH_SHORT,
            ).show()
            return
        }
        Snackbar.make(
            binding.root,
            getString(R.string.source_marked_read, story.src),
            Snackbar.LENGTH_LONG,
        ).setAction(R.string.undo) { vm.restoreUnread(marked) }.show()
    }

    private fun disableSource(sourceId: String, sourceName: String) {
        vm.disableSource(sourceId)
        Snackbar.make(
            binding.root,
            getString(R.string.source_disabled, sourceName),
            Snackbar.LENGTH_LONG,
        ).setAction(R.string.undo) { vm.enableSource(sourceId) }.show()
    }

    override fun onToggleSave(story: Story) {
        val before = graph.settings.saved.value
        val nowSaved = vm.toggleSaved(story)
        Snackbar.make(
            binding.root,
            getString(if (nowSaved) R.string.saved_story else R.string.removed),
            Snackbar.LENGTH_LONG,
        ).setAction(R.string.undo) { vm.restoreSaved(before) }.show()
    }

    override fun onShare(story: Story) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "${story.title}\n${story.url}")
            putExtra(Intent.EXTRA_SUBJECT, story.title)
        }
        startActivity(Intent.createChooser(intent, getString(R.string.share)))
    }

    override fun onCoverage(story: Story) {
        val cluster = story.cluster.ifEmpty { listOf(story) }
        val labels = cluster.map { "${it.src}: ${it.title}" }.toTypedArray()
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.coverage)
            .setItems(labels) { _, which ->
                val selected = cluster[which]
                onOpen(selected.copy(cluster = cluster))
            }
            .show()
    }

    override fun onSortClick() = vm.sortRowClick()

    override fun onApplyPending() = vm.applyPending()

    override fun onEmptyAction(action: String) {
        when (action) {
            "sources" -> startActivity(Intent(this, SourcesActivity::class.java))
            "retry" -> refreshFromUi()
            "clear" -> vm.setQuery("")
        }
    }

    // ---------- Menus ----------

    private fun showLayoutMenu() {
        val popup = PopupMenu(this, binding.btnLayout)
        val labels = listOf(R.string.lay_list, R.string.lay_cards, R.string.lay_magazine, R.string.lay_compact)
        labels.forEachIndexed { index, label ->
            popup.menu.add(0, index, index, getString(label)).isCheckable = true
        }
        popup.menu.setGroupCheckable(0, true, true)
        popup.menu.findItem(vm.ui.value.layout)?.isChecked = true
        popup.setOnMenuItemClickListener { item ->
            vm.setLayout(item.itemId)
            true
        }
        popup.show()
    }

}
