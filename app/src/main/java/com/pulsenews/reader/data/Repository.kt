package com.pulsenews.reader.data

import com.pulsenews.reader.util.Diagnostics
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.atomic.AtomicInteger

/** Owns feed fetching, the offline cache and the stable snapshot shown in the list. */
class Repository(
    private val db: PulseStore,
    private val settings: SettingsStore,
    private val network: Network,
    private val scope: CoroutineScope,
) {
    private val lock = Any()
    private var cache: Map<String, CachedFeed> = emptyMap()
    @Volatile private var loaded = false

    @Volatile private var running = false
    @Volatile private var queued = false
    @Volatile private var queuedManual = false
    @Volatile private var queuedForceAll = false

    companion object {
        /** Per-source automatic refresh age and per-run budget protect hundreds of feeds. */
        private const val AUTO_SOURCE_MIN_AGE_MS = 15 * 60 * 1000L
        private const val AUTO_REFRESH_BUDGET_MS = 90_000L
    }

    /** Live, freshly clustered stories. */
    val live = MutableStateFlow<List<Story>>(emptyList())

    /** The stable list the UI reads; background refreshes do not reorder it. */
    val snapshot = MutableStateFlow<List<Story>>(emptyList())
    val pending = MutableStateFlow(false)
    val refreshing = MutableStateFlow(false)
    val initialized = MutableStateFlow(false)
    val settled = MutableStateFlow(false)
    val health = MutableStateFlow<Map<String, FeedHealth>>(emptyMap())
    val lastUpdated = MutableStateFlow(0L)

    var watchListener: ((List<Story>) -> Unit)? = null

    fun start() {
        scope.launch {
            ensureLoaded()
            if (snapshot.value.isEmpty() || hasStaleSources()) refresh(false)
        }
    }

    suspend fun ensureLoaded() {
        if (loaded) return
        val (feeds, storedReadIds, statReadIds) = withContext(Dispatchers.IO) {
            Triple(db.loadFeeds(), db.loadReadIds(), db.loadStatReadIds())
        }
        settings.hydrateReadIds(storedReadIds, statReadIds)
        synchronized(lock) {
            if (!loaded) {
                cache = feeds
                loaded = true
            }
        }
        health.value = feeds.mapValues { it.value.health }
        lastUpdated.value = feeds.values.maxOfOrNull { it.health.fetchedAt } ?: 0L
        recompute(applySnapshot = true)
        initialized.value = true
    }

    fun onSourcesChanged() {
        scope.launch {
            ensureLoaded()
            recompute(applySnapshot = true)
            // Apply the new source list immediately, but only fetch feeds that are actually stale
            // (new outlets have fetchedAt = 0), not every enabled outlet again.
            refresh(manual = true, forceAll = false)
        }
    }

    /** Re-apply local scoring changes (priority outlets, mutes) without a network fetch. */
    fun reorder() {
        scope.launch {
            ensureLoaded()
            recompute(applySnapshot = true)
        }
    }

    fun applyPending() {
        if (live.value.isNotEmpty()) snapshot.value = live.value
        pending.value = false
        settled.value = true
    }

    fun refresh(manual: Boolean, forceAll: Boolean = manual) {
        scope.launch { enqueueRefresh(manual, forceAll) }
    }

    private suspend fun enqueueRefresh(manual: Boolean, forceAll: Boolean) {
        synchronized(lock) {
            if (running) {
                queued = true
                if (manual) queuedManual = true
                if (forceAll) queuedForceAll = true
                return
            }
            running = true
            queued = false
            queuedManual = false
            queuedForceAll = false
        }
        var nextManual = manual
        var nextForceAll = forceAll
        try {
            while (true) {
                refreshing.value = true
                try {
                    ensureLoaded()
                    refreshNowInternal(nextManual, nextForceAll)
                } finally {
                    refreshing.value = false
                }
                // Re-check queued under the lock so a concurrent refresh() cannot be lost
                // between the check and clearing running.
                val next: Pair<Boolean, Boolean>? = synchronized(lock) {
                    if (!queued) {
                        running = false
                        null
                    } else {
                        val pending = queuedManual to queuedForceAll
                        queued = false
                        queuedManual = false
                        queuedForceAll = false
                        pending
                    }
                }
                if (next == null) return
                nextManual = next.first
                nextForceAll = next.second
            }
        } catch (t: Throwable) {
            synchronized(lock) { running = false }
            refreshing.value = false
            if (t !is CancellationException) {
                Diagnostics.warn("Refresh", "refresh worker failed", t)
            }
            throw t
        }
    }

    /** Used by the background JobService. */
    suspend fun refreshNow(manual: Boolean) {
        ensureLoaded()
        refreshing.value = true
        try {
            refreshNowInternal(manual, forceAll = manual)
        } finally {
            refreshing.value = false
        }
    }

    private suspend fun refreshNowInternal(manual: Boolean, forceAll: Boolean) {
        val enabled = settings.enabledSources.value
        val custom = settings.customFeeds.value
        val allSources = enabled.mapNotNull { NewsSources.BY_ID[it] } +
            custom.mapIndexed { index, url -> FeedParser.customSource(index, url) }
        if (allSources.isEmpty()) {
            recompute(applySnapshot = true)
            settled.value = true
            return
        }
        val now = System.currentTimeMillis()
        val sources = allSources
            .filter { source ->
                forceAll || now - fetchedAt(source.id) > AUTO_SOURCE_MIN_AGE_MS
            }
            // Oldest first: a large source list drains fairly instead of starving the tail.
            .sortedBy { fetchedAt(it.id) }
        if (sources.isEmpty()) {
            recompute(applySnapshot = manual || !settled.value)
            settled.value = true
            return
        }
        val deadline = if (forceAll) Long.MAX_VALUE else now + AUTO_REFRESH_BUDGET_MS
        val completed = AtomicInteger(0)
        val failed = AtomicInteger(0)
        coroutineScope {
            val semaphore = Semaphore(6)
            sources.map { source ->
                async(Dispatchers.IO) {
                    semaphore.withPermit {
                        if (System.currentTimeMillis() > deadline) return@withPermit
                        if (!fetchSource(source, now).health.ok) failed.incrementAndGet()
                        // First content appears after a few feeds instead of waiting for every
                        // outlet; subsequent refreshes still apply only at the end (or pending bar).
                        if (completed.incrementAndGet() >= 4 && !settled.value && snapshot.value.isEmpty()) {
                            recompute(applySnapshot = true)
                        }
                    }
                }
            }.awaitAll()
        }
        if (failed.get() > 0) {
            Diagnostics.warn("Refresh", "${failed.get()} feed(s) failed to refresh")
        }
        recompute(applySnapshot = manual || !settled.value)
        settled.value = true
        lastUpdated.value = currentFeeds().maxOfOrNull { it.health.fetchedAt } ?: System.currentTimeMillis()
        notifyWatchlist()
    }

    private fun fetchedAt(sourceId: String): Long =
        synchronized(lock) { cache[sourceId]?.health?.fetchedAt ?: 0L }

    /** True when any enabled feed is due for an automatic refresh (or has never loaded). */
    fun hasStaleSources(): Boolean {
        if (!loaded) return true
        val now = System.currentTimeMillis()
        val ids = settings.enabledSources.value + settings.customFeeds.value.indices.map { "custom$it" }
        return ids.any { now - fetchedAt(it) > AUTO_SOURCE_MIN_AGE_MS }
    }

    private fun currentFeeds(): List<CachedFeed> {
        val ids = settings.enabledSources.value + settings.customFeeds.value.indices.map { "custom$it" }
        return ids.mapNotNull { synchronized(lock) { cache[it] } }
    }

    private suspend fun fetchSource(source: NewsSource, now: Long): CachedFeed {
        val cached = synchronized(lock) { cache[source.id] }
        var code = 0
        return try {
            val result = network.get(
                source.url,
                etag = cached?.etag.orEmpty(),
                lastModified = cached?.lastModified.orEmpty(),
            )
            code = result.code
            if (result.code == 304 && cached != null) {
                return store(cached.copy(health = FeedHealth(source.id, true, 304, "", now)))
            }
            if (!result.successful) throw IOException("HTTP ${result.code}")
            var stories = FeedParser.parse(source, result.body, now)
            if (stories.isEmpty() && source.id.startsWith("custom")) {
                val fallback = fetchRss2Json(source, now)
                if (fallback.isNotEmpty()) stories = fallback
            }
            store(
                CachedFeed(
                    sourceId = source.id,
                    stories = stories,
                    health = FeedHealth(source.id, true, result.code, "", now),
                    etag = result.etag.ifBlank { cached?.etag.orEmpty() },
                    lastModified = result.lastModified.ifBlank { cached?.lastModified.orEmpty() },
                    // Parsed stories are enough for offline/304 handling; avoid rewriting raw XML
                    // on every refresh (several MB of needless SQLite I/O per hour).
                    raw = "",
                )
            )
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            if (source.id.startsWith("custom")) {
                try {
                    val fallback = fetchRss2Json(source, now)
                    if (fallback.isNotEmpty()) {
                        return store(
                            CachedFeed(
                                sourceId = source.id,
                                stories = fallback,
                                health = FeedHealth(source.id, true, 200, "", now),
                                raw = "",
                            )
                        )
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // Custom fallback failure is included in the single refresh failure summary.
                }
            }
            val safeError = Diagnostics.redact(e.message ?: "network error")
            val failure = FeedHealth(
                sourceId = source.id,
                ok = false,
                code = if (code in 200..299) 0 else code,
                error = safeError,
                fetchedAt = now,
            )
            store(cached?.copy(health = failure) ?: CachedFeed(source.id, emptyList(), failure))
        }
    }

    private suspend fun fetchRss2Json(source: NewsSource, now: Long): List<Story> {
        val url = "https://api.rss2json.com/v1/api.json?rss_url=" +
            URLEncoder.encode(source.url, "UTF-8") + "&count=15"
        val result = network.get(url)
        if (!result.successful) throw IOException("HTTP ${result.code}")
        return FeedParser.parseRss2Json(source, result.body, now)
    }

    private fun store(feed: CachedFeed): CachedFeed {
        synchronized(lock) { cache = cache + (feed.sourceId to feed) }
        db.saveFeed(feed)
        health.update { it + (feed.sourceId to feed.health) }
        return feed
    }

    private fun recompute(applySnapshot: Boolean) {
        val enabled = settings.enabledSources.value
        val custom = settings.customFeeds.value
        val stories = mutableListOf<Story>()
        enabled.forEach { id ->
            synchronized(lock) { cache[id] }?.stories?.let(stories::addAll)
        }
        custom.indices.forEach { index ->
            synchronized(lock) { cache["custom$index"] }?.stories?.let(stories::addAll)
        }
        val clustered = Clustering.cluster(stories) { settings.isPriority(it) }
        live.value = clustered
        if (applySnapshot || snapshot.value.isEmpty()) {
            snapshot.value = clustered
            pending.value = false
        } else {
            pending.value = clustered.isNotEmpty() &&
                Clustering.signature(clustered) != Clustering.signature(snapshot.value)
        }
    }

    private fun notifyWatchlist() {
        val watches = settings.watches.value
        if (watches.isEmpty()) return
        val alerted = settings.watchAlerted.value.toSet()
        val hits = live.value.filter { story ->
            if (alerted.contains(story.id)) return@filter false
            val title = story.title.lowercase(java.util.Locale.ROOT)
            watches.any { word -> title.contains(word) }
        }.take(3)
        if (hits.isEmpty()) return
        settings.markWatchAlerted(hits.map { it.id })
        watchListener?.invoke(hits)
    }
}
