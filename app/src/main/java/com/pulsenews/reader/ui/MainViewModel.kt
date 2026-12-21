package com.pulsenews.reader.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pulsenews.reader.PulseApp
import com.pulsenews.reader.R
import com.pulsenews.reader.data.NewsSources
import com.pulsenews.reader.data.Story
import com.pulsenews.reader.data.isRead
import com.pulsenews.reader.data.readIdentityIds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.channels.Channel

data class UiState(
    val initialized: Boolean = false,
    val refreshing: Boolean = false,
    val pendingNew: Boolean = false,
    val news: List<Story> = emptyList(),
    val hero: Story? = null,
    val grouped: Boolean = false,
    val layout: Int = 0,
    val sort: String = "hot",
    val category: String = "all",
    val categories: List<String> = emptyList(),
    val query: String = "",
    val searchOpen: Boolean = false,
    val srcFilter: String = "",
    val srcFilterName: String = "",
    val unreadOnly: Boolean = false,
    val hasPriority: Boolean = false,
    val readIds: Set<String> = emptySet(),
    val savedIds: Set<String> = emptySet(),
    val savedCount: Int = 0,
    val fontSize: Int = 1,
    val emptyText: String = "",
    val emptyHint: String = "",
    val emptyAction: String? = null,
    val totalNews: Int = 0,
    val endText: String = "",
)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val graph = (app as PulseApp).graph
    private val settings = graph.settings
    private val repo = graph.repository

    private val _ui = MutableStateFlow(UiState())
    val ui: StateFlow<UiState> = _ui.asStateFlow()

    private var query = ""
    private var searchOpen = false
    private var srcFilter = ""
    private var srcFilterName = ""
    private var lastCat = "all"
    private val recomputeRequests = Channel<Unit>(Channel.CONFLATED)

    // Pagination: the filtered pool is shown in growing windows (no hard cap); scrolling near
    // the end loads the next window until the whole pool is displayed.
    @Volatile private var displayLimit = DISPLAY_PAGE
    @Volatile private var filteredSize = 0
    @Volatile private var loadMorePending = false
    private var displayKey = ""

    private companion object {
        const val DISPLAY_PAGE = 200
    }

    init {
        // One conflated worker: filtering/sorting never runs on the main thread and bursts are
        // coalesced, even with hundreds of sources emitting health/feed updates.
        viewModelScope.launch(Dispatchers.Default) {
            for (request in recomputeRequests) doRecompute()
        }
        observe(repo.snapshot)
        observe(repo.live)
        observe(repo.pending)
        observe(repo.refreshing)
        observe(repo.initialized)
        observe(repo.settled)
        observe(settings.readIds)
        observe(settings.saved)
        observe(settings.srcPrio)
        observe(settings.mutes)
        observe(settings.muffleMuted)
        observe(settings.ncat)
        observe(settings.sort)
        observe(settings.layout)
        observe(settings.unreadOnly)
        observe(settings.fontSize)
        observe(settings.enabledSources)
    }

    private fun <T> observe(flow: StateFlow<T>) {
        viewModelScope.launch { flow.collect { recompute() } }
    }

    private fun effectiveCategory(): String {
        val preferred = settings.ncat.value
        val enabled = settings.enabledSources.value
        val enabledCats = NewsSources.CATEGORY_ORDER.filter { cat ->
            NewsSources.ALL.any { it.category == cat && enabled.contains(it.id) }
        }
        return when {
            preferred == "saved" || preferred == "unread" || preferred == "priority" -> preferred
            preferred in enabledCats -> preferred
            else -> "all"
        }
    }

    private var recomputePosted = false

    /** Coalesce bursts of flow emissions (startup, refresh, settings changes) into one pass/frame. */
    fun recompute() {
        recomputeRequests.trySend(Unit)
    }

    private fun doRecompute() {
        val app = getApplication<Application>()
        val catNow = effectiveCategory()
        val enabledCats = NewsSources.CATEGORY_ORDER.filter { cat ->
            NewsSources.ALL.any { it.category == cat && settings.enabledSources.value.contains(it.id) }
        }
        val readSet = settings.readIds.value
        val savedList = settings.saved.value
        val savedIds = savedList.mapTo(HashSet()) { it.id }
        val mutes = settings.mutes.value
        val base = repo.snapshot.value.ifEmpty { repo.live.value }
        val newsUnique = base.map { story ->
            story.copy(muted = mutes.any { word -> story.title.lowercase().contains(word) })
        }.filter { settings.muffleMuted.value || !it.muted }

        // The snapshot order is the clustered hot order; "new" re-sorts by time.
        val sorted = if (settings.sort.value == "new") {
            newsUnique.sortedByDescending { it.time }
        } else newsUnique

        val pool = when (catNow) {
            "saved" -> savedList
            "unread" -> sorted.filter { !it.isRead(readSet) }
            "priority" -> sorted.filter { settings.isPriority(it) }
            else -> sorted
        }
        val catFiltered = if (catNow == "all" || catNow == "saved" || catNow == "unread" || catNow == "priority") {
            pool
        } else pool.filter { it.cat == catNow }
        val srcFiltered = if (srcFilter.isEmpty()) catFiltered else catFiltered.filter {
            it.srcId == srcFilter || it.src == srcFilterName
        }
        val q = query.trim().lowercase()
        val searched = if (q.isEmpty()) srcFiltered else srcFiltered.filter {
            it.title.lowercase().contains(q) || it.src.lowercase().contains(q) ||
                it.summary.lowercase().contains(q)
        }
        val unreadFiltered = if (settings.unreadOnly.value && catNow != "saved" && catNow != "unread") {
            searched.filter { !it.isRead(readSet) }
        } else searched
        val key = "$catNow|$query|$srcFilter|${settings.sort.value}|${settings.unreadOnly.value}"
        if (key != displayKey) {
            displayKey = key
            displayLimit = DISPLAY_PAGE
        }
        filteredSize = unreadFiltered.size
        val news = unreadFiltered.take(displayLimit)
        loadMorePending = false
        val endText = if (news.isEmpty()) "" else if (news.size < filteredSize) {
            app.getString(R.string.scroll_more, news.size, filteredSize)
        } else {
            app.resources.getQuantityString(R.plurals.stories_count, filteredSize, filteredSize) +
                " · " + app.getString(R.string.all_caught_up)
        }
        val layout = settings.layout.value
        val hero = if ((layout == 0 || layout == 3) && q.isEmpty() && srcFilter.isEmpty() &&
            (catNow == "saved" || catNow == "priority") &&
            news.isNotEmpty() && !news.first().muted
        ) news.first() else null
        val grouped = catNow == "all" && q.isEmpty() && srcFilter.isEmpty()

        val initialized = repo.initialized.value
        val refreshing = repo.refreshing.value
        val feedsFailed = settings.enabledSources.value.isNotEmpty() && base.isEmpty() &&
            initialized && !refreshing
        val emptyText = when {
            news.isNotEmpty() -> ""
            catNow == "saved" -> app.getString(R.string.saved_empty)
            settings.enabledSources.value.isEmpty() -> app.getString(R.string.no_sources)
            q.isNotEmpty() -> app.getString(R.string.no_match, query)
            feedsFailed -> app.getString(R.string.feeds_failed)
            !initialized || refreshing -> app.getString(R.string.loading)
            else -> app.getString(R.string.no_news)
        }
        val emptyAction = when {
            news.isNotEmpty() -> null
            settings.enabledSources.value.isEmpty() -> "sources"
            feedsFailed -> "retry"
            q.isNotEmpty() -> "clear"
            else -> null
        }

        _ui.value = UiState(
            initialized = initialized,
            refreshing = refreshing,
            pendingNew = repo.pending.value && repo.settled.value,
            news = news,
            hero = hero,
            grouped = grouped,
            layout = layout,
            sort = settings.sort.value,
            category = catNow,
            categories = enabledCats,
            query = query,
            searchOpen = searchOpen,
            srcFilter = srcFilter,
            srcFilterName = srcFilterName,
            unreadOnly = settings.unreadOnly.value,
            hasPriority = settings.srcPrio.value.isNotEmpty(),
            readIds = readSet,
            savedIds = savedIds,
            savedCount = savedList.size,
            fontSize = settings.fontSize.value,
            emptyText = emptyText,
            emptyHint = if (catNow == "saved" && savedList.isEmpty()) {
                app.getString(R.string.saved_hint)
            } else "",
            emptyAction = emptyAction,
            totalNews = filteredSize,
            endText = endText,
        )
    }

    // ---------- Actions ----------

    fun openSearch() {
        searchOpen = true
        recompute()
    }

    fun closeSearch() {
        searchOpen = false
        query = ""
        recompute()
    }

    fun setQuery(value: String) {
        query = value
        recompute()
    }

    fun setCategory(cat: String) {
        if (cat != "saved") lastCat = cat
        settings.setCategory(cat)
        recompute()
    }

    fun toggleSavedTab() {
        if (effectiveCategory() == "saved") {
            settings.setCategory(lastCat.ifBlank { "all" })
        } else {
            lastCat = settings.ncat.value
            settings.setCategory("saved")
        }
        recompute()
    }

    fun setSourceFilter(id: String, name: String) {
        srcFilter = id
        srcFilterName = name
        recompute()
    }

    fun clearSourceFilter() {
        srcFilter = ""
        srcFilterName = ""
        recompute()
    }

    fun toggleSort() {
        settings.setSort(if (settings.sort.value == "hot") "new" else "hot")
        recompute()
    }

    fun sortRowClick() = toggleSort()

    fun setLayout(value: Int) {
        settings.setLayout(value)
        recompute()
    }

    fun setUnreadOnly(value: Boolean) {
        settings.setUnreadOnly(value)
        recompute()
    }

    /** Grow the display window by one page; coalesced until the recompute applies it. */
    fun loadMore() {
        if (loadMorePending || displayLimit >= filteredSize) return
        loadMorePending = true
        displayLimit += DISPLAY_PAGE
        recompute()
    }

    fun refreshManual() {
        repo.refresh(manual = true)
        recompute()
    }

    fun applyPending() {
        repo.applyPending()
        recompute()
    }

    fun toggleSaved(story: Story): Boolean {
        val result = settings.toggleSaved(story)
        recompute()
        return result
    }

    fun toggleRead(story: Story): Boolean {
        val result = !story.isRead(settings.readIds.value)
        val ids = story.readIdentityIds()
        if (result) settings.markAllRead(ids) else settings.markUnread(ids)
        recompute()
        return result
    }

    fun restoreSaved(stories: List<Story>) {
        settings.restoreSaved(stories)
        recompute()
    }
}
