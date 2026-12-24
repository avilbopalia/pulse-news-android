package com.pulsenews.reader.data

import android.content.Context
import android.content.SharedPreferences
import com.pulsenews.reader.util.todayKey
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.Executors

/** User choices and triage state. Small choices use prefs; read history and bodies use SQLite. */
class SettingsStore(context: Context, private val db: PulseDb) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("pulse_prefs", Context.MODE_PRIVATE)
    // JSON serialization and SQLite writes must not block the UI thread.
    private val persistence = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "pulse-prefs").apply { isDaemon = true }
    }

    init {
        // AI features were removed in 1.4.0; drop any leftover keys (incl. the encrypted API key).
        prefs.edit()
            .remove("ai_key").remove("ai_on").remove("ai_hot").remove("ai_model")
            .remove("ai_calls").remove("ai_hot_cache")
            .apply()
    }

    val enabledSources = MutableStateFlow(loadEnabled())
    val readIds = MutableStateFlow(loadStringList("read_ids", 500).toSet())
    val saved = MutableStateFlow(StoryJson.listFromJson(prefs.getString("saved", null)))
    val srcPrio = MutableStateFlow(loadStringList("src_prio", 100))
    val mutes = MutableStateFlow(loadStringList("mutes", 200))
    val watches = MutableStateFlow(loadStringList("watches", 100))
    val watchAlerted = MutableStateFlow(loadStringList("watch_alerted", 200))
    val customFeeds = MutableStateFlow(loadStringList("custom_feeds", 3))

    val ncat = MutableStateFlow(prefs.getString("ncat", "all") ?: "all")
    val sort = MutableStateFlow(prefs.getString("sort", "hot") ?: "hot")
    val layout = MutableStateFlow(prefs.getInt("layout", 0))
    val unreadOnly = MutableStateFlow(prefs.getBoolean("unread_only", false))
    val muffleMuted = MutableStateFlow(prefs.getBoolean("muffle_muted", false))
    val fontSize = MutableStateFlow(prefs.getInt("font_size", 1))
    val readerFont = MutableStateFlow(prefs.getString("reader_font", "sans") ?: "sans")
    val readerTheme = MutableStateFlow(prefs.getString("reader_theme", "auto") ?: "auto")
    val appTheme = MutableStateFlow(prefs.getString("app_theme", "system") ?: "system")
    val notificationsEnabled = MutableStateFlow(prefs.getBoolean("notifications", true))
    val autoReadOnScroll = MutableStateFlow(prefs.getBoolean("auto_read_scroll", false))

    val artFetches = MutableStateFlow(prefs.getInt("art_fetches", 0))
    val readStats = MutableStateFlow(loadReadStats())

    private fun loadEnabled(): Set<String> {
        val stored = prefs.getStringSet("enabled_sources", null)
        val valid = stored?.filter { NewsSources.BY_ID.containsKey(it) }?.toSet()
        val base = if (stored == null) NewsSources.DEFAULT_ENABLED else valid.orEmpty()
        val version = prefs.getInt("source_version", 0)
        val migrated = base +
            (if (version < 2) NewsSources.ADDED_IN_V2 else emptySet()) +
            (if (version < 3) NewsSources.ADDED_IN_V3 else emptySet()) +
            (if (version < 4) NewsSources.ADDED_IN_V4 else emptySet()) +
            (if (version < 5) NewsSources.ADDED_IN_V5 else emptySet())
        val result = migrated.filter { NewsSources.BY_ID.containsKey(it) }.toSet()
        if (version < 5 || stored == null) {
            prefs.edit()
                .putStringSet("enabled_sources", result)
                .putInt("source_version", 5)
                .apply()
        }
        return result
    }

    private fun loadStringList(key: String, cap: Int): List<String> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        return try {
            val a = JSONArray(raw)
            buildList {
                for (i in 0 until a.length()) add(a.optString(i))
            }.filter { it.isNotBlank() }.takeLast(cap)
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun putStringAsync(key: String, value: () -> String) {
        persistence.execute {
            prefs.edit().putString(key, value()).apply()
        }
    }

    private fun putStringList(key: String, values: List<String>, cap: Int) {
        val capped = values.takeLast(cap)
        putStringAsync(key) { JSONArray(capped).toString() }
    }

    private fun loadReadStats(): ReadStats = try {
        val o = JSONObject(prefs.getString("read_stats", null) ?: return ReadStats())
        val hist = o.optJSONArray("hist")?.let { a ->
            List(7) { i -> if (i < a.length()) a.optInt(i) else 0 }
        } ?: List(7) { 0 }
        ReadStats(o.optString("day"), o.optInt("count"), hist)
    } catch (_: Exception) {
        ReadStats()
    }

    // ---------- Read state ----------

    /** Merges SQLite history with the legacy prefs history once, before the first feed render. */
    @Synchronized
    fun hydrateReadIds(stored: Set<String>) {
        val current = readIds.value
        readIds.value = capReadHistory(stored + current)
        val missing = current - stored
        persistence.execute {
            if (missing.isNotEmpty()) db.saveReadIds(missing)
            prefs.edit().remove("read_ids").apply()
        }
    }

    private fun putReadIdsAsync(ids: Collection<String>) {
        val snapshot = ids.toList()
        persistence.execute { db.saveReadIds(snapshot) }
    }

    private fun capReadHistory(ids: Set<String>): Set<String> =
        if (ids.size <= 20_000) ids else ids.toList().takeLast(20_000).toSet()

    fun isRead(id: String): Boolean = readIds.value.contains(id)

    @Synchronized
    fun markRead(id: String) {
        if (id.isBlank() || readIds.value.contains(id)) return
        readIds.value = capReadHistory(readIds.value + id)
        putReadIdsAsync(listOf(id))
    }

    fun markUnread(id: String) = markUnread(listOf(id))

    @Synchronized
    fun markUnread(ids: Collection<String>) {
        val next = readIds.value - ids
        if (next == readIds.value) return
        readIds.value = next
        val snapshot = ids.toList()
        persistence.execute { db.deleteReadIds(snapshot) }
    }

    fun toggleRead(id: String): Boolean {
        return if (readIds.value.contains(id)) {
            markUnread(id)
            false
        } else {
            markRead(id)
            true
        }
    }

    @Synchronized
    fun markAllRead(ids: Collection<String>) {
        val newIds = ids.filter { it.isNotBlank() && !readIds.value.contains(it) }
        if (newIds.isEmpty()) return
        readIds.value = capReadHistory(readIds.value + newIds)
        putReadIdsAsync(newIds)
    }

    @Synchronized
    fun clearRead() {
        readIds.value = emptySet()
        persistence.execute {
            db.clearReadIds()
            prefs.edit().remove("read_ids").apply()
        }
    }

    /** Called when an article body has actually been read/loaded. */
    @Synchronized
    fun recordArticleRead(id: String) {
        if (readIds.value.contains(id)) return
        markRead(id)
        val today = todayKey()
        val current = readStats.value
        val sameDay = current.day == today
        val next = if (sameDay) {
            ReadStats(today, current.count + 1, current.hist.dropLast(1) + (current.hist.last() + 1))
        } else {
            ReadStats(today, 1, current.hist.drop(1) + 1)
        }
        readStats.value = next
        putStringAsync("read_stats") {
            JSONObject().apply {
                put("day", next.day)
                put("count", next.count)
                put("hist", JSONArray(next.hist))
            }.toString()
        }
    }

    // ---------- Saved ----------

    fun isSaved(id: String): Boolean = saved.value.any { it.id == id }

    /** @return true when the story is now saved. */
    @Synchronized
    fun toggleSaved(story: Story): Boolean {
        val nowSaved: Boolean
        val next: List<Story>
        if (isSaved(story.id)) {
            nowSaved = false
            next = saved.value.filter { it.id != story.id }
        } else {
            nowSaved = true
            next = (listOf(story.copy(cluster = emptyList(), muted = false)) + saved.value).take(500)
        }
        saved.value = next
        putStringAsync("saved") { StoryJson.listToJson(next) }
        return nowSaved
    }

    @Synchronized
    fun restoreSaved(stories: List<Story>) {
        saved.value = stories
        putStringAsync("saved") { StoryJson.listToJson(stories) }
    }

    // ---------- Sources / filters ----------

    @Synchronized
    fun setSourceEnabled(id: String, enabled: Boolean) {
        val next = if (enabled) enabledSources.value + id else enabledSources.value - id
        enabledSources.value = next.filter { NewsSources.BY_ID.containsKey(it) }.toSet()
        prefs.edit().putStringSet("enabled_sources", enabledSources.value).apply()
    }

    @Synchronized
    fun togglePriority(id: String) {
        val next = if (srcPrio.value.contains(id)) srcPrio.value - id else listOf(id) + srcPrio.value
        srcPrio.value = next
        putStringList("src_prio", next, 100)
    }

    fun isPriority(story: Story): Boolean =
        srcPrio.value.contains(story.srcId) || srcPrio.value.contains(story.src)

    @Synchronized
    fun addMute(word: String) {
        val w = word.trim().lowercase(Locale.ROOT)
        if (w.isEmpty() || mutes.value.contains(w)) return
        val next = mutes.value + w
        mutes.value = next
        putStringList("mutes", next, 200)
    }

    @Synchronized
    fun removeMute(word: String) {
        val next = mutes.value.filter { it != word }
        mutes.value = next
        putStringList("mutes", next, 200)
    }

    @Synchronized
    fun addWatch(word: String) {
        val w = word.trim().lowercase(Locale.ROOT)
        if (w.isEmpty() || watches.value.contains(w)) return
        val next = watches.value + w
        watches.value = next
        putStringList("watches", next, 100)
    }

    @Synchronized
    fun removeWatch(word: String) {
        val next = watches.value.filter { it != word }
        watches.value = next
        putStringList("watches", next, 100)
    }

    @Synchronized
    fun markWatchAlerted(ids: List<String>) {
        val next = (watchAlerted.value + ids).distinct().takeLast(200)
        watchAlerted.value = next
        putStringList("watch_alerted", next, 200)
    }

    @Synchronized
    fun addCustomFeed(url: String) {
        if (customFeeds.value.size >= 3 || customFeeds.value.contains(url)) return
        val next = customFeeds.value + url
        customFeeds.value = next
        putStringList("custom_feeds", next, 3)
    }

    @Synchronized
    fun removeCustomFeed(url: String) {
        val next = customFeeds.value.filter { it != url }
        customFeeds.value = next
        putStringList("custom_feeds", next, 3)
    }

    // ---------- Scalars ----------

    fun setCategory(value: String) = update("ncat", value) { ncat.value = it }
    fun setSort(value: String) = update("sort", value) { sort.value = it }
    fun setLayout(value: Int) = updateInt("layout", value) { layout.value = it }
    fun setUnreadOnly(value: Boolean) = updateBool("unread_only", value) { unreadOnly.value = it }
    fun setMuffleMuted(value: Boolean) = updateBool("muffle_muted", value) { muffleMuted.value = it }
    fun setFontSize(value: Int) = updateInt("font_size", value) { fontSize.value = it }
    fun setReaderFont(value: String) = update("reader_font", value) { readerFont.value = it }
    fun setReaderTheme(value: String) = update("reader_theme", value) { readerTheme.value = it }
    fun setAppTheme(value: String) = update("app_theme", value) { appTheme.value = it }
    fun setNotificationsEnabled(value: Boolean) =
        updateBool("notifications", value) { notificationsEnabled.value = it }
    fun setAutoReadOnScroll(value: Boolean) =
        updateBool("auto_read_scroll", value) { autoReadOnScroll.value = it }

    @Synchronized
    fun incArtFetches() {
        val next = artFetches.value + 1
        artFetches.value = next
        prefs.edit().putInt("art_fetches", next).apply()
    }

    private fun update(key: String, value: String, apply: (String) -> Unit) {
        apply(value)
        prefs.edit().putString(key, value).apply()
    }

    private fun updateInt(key: String, value: Int, apply: (Int) -> Unit) {
        apply(value)
        prefs.edit().putInt(key, value).apply()
    }

    private fun updateBool(key: String, value: Boolean, apply: (Boolean) -> Unit) {
        apply(value)
        prefs.edit().putBoolean(key, value).apply()
    }
}
