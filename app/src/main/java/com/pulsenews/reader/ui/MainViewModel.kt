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
import com.pulsenews.reader.util.Diagnostics
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale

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
    val hasUnreadOnPage: Boolean = false,
    val fontSize: Int = 1,
    val emptyText: String = "",
    val emptyHint: String = "",
    val emptyAction: String? = null,
    val totalNews: Int = 0,
    val endText: String = "",
    val refreshUpdatedAt: Long = 0L,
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
    @Volatile private var pageStories: List<Story> = emptyList()
    private var displayKey = ""

    private companion object {
        const val DISPLAY_PAGE = 200
    }

    init {
        // One conflated worker: filtering/sorting never runs on the main thread and bursts are
        // coalesced, even with hundreds of sources emitting health/feed updates.
        viewModelScope.launch(Dispatchers.Default) {
            for (request in recomputeRequests) {
                try {
                    doRecompute()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (e: Exception) {
                    // Keep the worker alive so one bad state cannot freeze the feed.
                    Diagnostics.warn("ViewModel", "feed recompute failed", e)
                }
            }
        }
        observe(repo.snapshot)
        observe(repo.live)
        observe(repo.pending)
        observe(repo.refreshing)
        observe(repo.initialized)
        observe(repo.settled)
        observe(repo.lastUpdated)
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

    /** Coalesce bursts of flow emissions (startup, refresh, settings changes) into one pass/frame. */
    fun recompute() {
        recomputeRequests.trySend(Unit)
    }

    private fun doRecompute() {
        val app = getApplication<Application>()
        val catNow = effectiveCategory()
        val enabled = settings.enabledSources.value
        val enabledCats = NewsSources.CATEGORY_ORDER.filter { cat ->
            NewsSources.ALL.any { it.category == cat && enabled.contains(it.id) }
        }
        val readSet = settings.readIds.value
        val savedList = settings.saved.value
        val savedIds = savedList.mapTo(HashSet()) { it.id }
        val mutedWords = settings.mutes.value.map { it.lowercase(Locale.ROOT) }
        val base = repo.snapshot.value.ifEmpty { repo.live.value }
        val muffle = settings.muffleMuted.value
        val newsUnique = base.map { story ->
            if (mutedWords.isEmpty()) {
                story
            } else {
                val title = story.title.lowercase(Locale.ROOT)
                story.copy(muted = mutedWords.any { word -> title.contains(word) })
            }
        }.filter { muffle || !it.muted }

        val sort = settings.sort.value
        // The snapshot order is the clustered hot order; "new" re-sorts by time.
        val sorted = if (sort == "new") {
            newsUnique.sortedByDescending { it.time }
        } else newsUnique

        val srcPrio = settings.srcPrio.value
        val pool = when (catNow) {
            "saved" -> savedList
            "unread" -> sorted.filter { !it.isRead(readSet) }
            "priority" -> sorted.filter { srcPrio.contains(it.srcId) || srcPrio.contains(it.src) }
            else -> sorted
        }
        val catFiltered = if (catNow == "all" || catNow == "saved" || catNow == "unread" || catNow == "priority") {
            pool
        } else pool.filter { it.cat == catNow }
        val srcFiltered = if (srcFilter.isEmpty()) catFiltered else catFiltered.filter {
            it.srcId == srcFilter || it.src == srcFilterName
        }
        val q = query.trim().lowercase(Locale.ROOT)
        val searched = if (q.isEmpty()) srcFiltered else srcFiltered.filter {
            it.title.lowercase(Locale.ROOT).contains(q) ||
                it.src.lowercase(Locale.ROOT).contains(q) ||
                it.summary.lowercase(Locale.ROOT).contains(q)
        }
        val unreadOnly = settings.unreadOnly.value
        val unreadFiltered = if (unreadOnly && catNow != "saved" && catNow != "unread") {
            searched.filter { !it.isRead(readSet) }
        } else searched
        val key = "$catNow|$query|$srcFilter|$sort|$unreadOnly"
        if (key != displayKey) {
            displayKey = key
            displayLimit = DISPLAY_PAGE
        }
        filteredSize = unreadFiltered.size
        pageStories = unreadFiltered
        val hasUnreadOnPage = unreadFiltered.any { !it.isRead(readSet) }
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
        val feedsFailed = enabled.isNotEmpty() && base.isEmpty() &&
            initialized && !refreshing
        val emptyText = when {
            news.isNotEmpty() -> ""
            catNow == "saved" -> app.getString(R.string.saved_empty)
            enabled.isEmpty() -> app.getString(R.string.no_sources)
            q.isNotEmpty() -> app.getString(R.string.no_match, query)
            feedsFailed -> app.getString(R.string.feeds_failed)
            !initialized || refreshing -> app.getString(R.string.loading)
            else -> app.getString(R.string.no_news)
        }
        val emptyAction = when {
            news.isNotEmpty() -> null
            enabled.isEmpty() -> "sources"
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
            sort = sort,
            category = catNow,
            categories = enabledCats,
            query = query,
            searchOpen = searchOpen,
            srcFilter = srcFilter,
            srcFilterName = srcFilterName,
            unreadOnly = unreadOnly,
            hasPriority = srcPrio.isNotEmpty(),
            readIds = readSet,
            savedIds = savedIds,
            savedCount = savedList.size,
            hasUnreadOnPage = hasUnreadOnPage,
            fontSize = settings.fontSize.value,
            emptyText = emptyText,
            emptyHint = if (catNow == "saved" && savedList.isEmpty()) {
                app.getString(R.string.saved_hint)
            } else "",
            emptyAction = emptyAction,
            totalNews = filteredSize,
            endText = endText,
            refreshUpdatedAt = repo.lastUpdated.value,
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

    /** Switch to the next/previous category page from a horizontal swipe. */
    fun swipeCategory(direction: Int) {
        val state = _ui.value
        val target = CategoryPaging.next(
            current = state.category,
            categories = state.categories,
            hasPriority = state.hasPriority,
            direction = direction,
        ) ?: return
        setCategory(target)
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

    /**
     * Marks every remaining unread story in the current filtered feed read (including pages not
     * loaded yet) plus any supplied pending IDs; returns all newly added IDs for undo.
     */
    fun markAllVisibleRead(extraIds: Collection<String> = emptyList()): List<String> {
        val read = settings.readIds.value
        val ids = (extraIds + pageStories.flatMap { it.readIdentityIds() })
            .distinct()
            .filter { it.isNotBlank() && it !in read }
        if (ids.isEmpty()) return emptyList()
        settings.markAllRead(ids)
        recompute()
        return ids
    }

    /** Marks every loaded story from one outlet read; returns the newly added read IDs for undo. */
    fun markSourceRead(sourceId: String, sourceName: String): List<String> {
        val read = settings.readIds.value
        val stories = (repo.snapshot.value + repo.live.value)
            .distinctBy { it.id }
            .filter { story ->
                story.srcId == sourceId || story.src == sourceName ||
                    story.cluster.any { it.srcId == sourceId || it.src == sourceName }
            }
        val ids = stories.flatMap { it.readIdentityIds() }.distinct().filterNot { it in read }
        if (ids.isNotEmpty()) {
            settings.markAllRead(ids)
            recompute()
        }
        return ids
    }

    /** Marks every currently filtered story on this page read; returns the new read IDs for undo. */
    fun markCurrentPageRead(): List<String> {
        val read = settings.readIds.value
        val ids = pageStories
            .filterNot { it.isRead(read) }
            .flatMap { it.readIdentityIds() }
            .distinct()
            .filterNot { it in read }
        if (ids.isNotEmpty()) {
            settings.markAllRead(ids)
            recompute()
        }
        return ids
    }

    fun restoreUnread(ids: Collection<String>) {
        settings.markUnread(ids)
        recompute()
    }

    fun disableSource(sourceId: String) {
        settings.setSourceEnabled(sourceId, false)
        if (srcFilter == sourceId) {
            srcFilter = ""
            srcFilterName = ""
        }
        repo.onSourcesChanged()
        recompute()
    }

    fun enableSource(sourceId: String) {
        settings.setSourceEnabled(sourceId, true)
        repo.onSourcesChanged()
        recompute()
    }
}
