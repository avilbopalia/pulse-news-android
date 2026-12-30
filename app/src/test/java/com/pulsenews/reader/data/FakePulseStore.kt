package com.pulsenews.reader.data

/** In-memory [PulseStore] for fast unit tests that do not need Android SQLite. */
class FakePulseStore : PulseStore {
    private val feeds = LinkedHashMap<String, CachedFeed>()
    private val readIds = LinkedHashSet<String>()
    private val statReadIds = LinkedHashSet<String>()
    private val articles = LinkedHashMap<String, CachedArticle>()
    private val highlights = LinkedHashMap<String, MutableMap<Int, Highlight>>()

    @Synchronized
    override fun loadFeeds(): Map<String, CachedFeed> = LinkedHashMap(feeds)

    @Synchronized
    override fun saveFeed(feed: CachedFeed) {
        feeds[feed.sourceId] = feed
    }

    @Synchronized
    override fun updateHealth(health: FeedHealth) {
        val existing = feeds[health.sourceId] ?: return
        feeds[health.sourceId] = existing.copy(health = health)
    }

    @Synchronized
    override fun loadReadIds(): Set<String> = LinkedHashSet(readIds)

    @Synchronized
    override fun saveReadIds(ids: Collection<String>) {
        ids.filter { it.isNotBlank() }.forEach { readIds.add(it) }
        while (readIds.size > 20_000) readIds.remove(readIds.first())
    }

    @Synchronized
    override fun deleteReadIds(ids: Collection<String>) {
        readIds.removeAll(ids.toSet())
    }

    @Synchronized
    override fun clearReadIds() {
        readIds.clear()
    }

    @Synchronized
    override fun loadStatReadIds(): Set<String> = LinkedHashSet(statReadIds)

    @Synchronized
    override fun saveStatReadId(id: String) {
        if (id.isBlank()) return
        statReadIds.add(id)
        while (statReadIds.size > 20_000) statReadIds.remove(statReadIds.first())
    }


    @Synchronized
    override fun getArticle(id: String): CachedArticle? = articles[id]

    @Synchronized
    override fun putArticle(article: CachedArticle, keep: Set<String>) {
        articles[article.id] = article
        val retained = (keep + article.id).toSet()
        val top40 = articles.values.sortedByDescending { it.fetchedAt }.take(40).mapTo(mutableSetOf()) { it.id }
        val survivors = top40 + retained
        articles.keys.filter { it !in survivors }.toList().forEach { articles.remove(it) }
    }

    @Synchronized
    override fun clearArticles() {
        articles.clear()
    }

    @Synchronized
    override fun getHighlights(articleId: String): Map<Int, Highlight> =
        LinkedHashMap(highlights[articleId].orEmpty())

    @Synchronized
    override fun putHighlight(h: Highlight) {
        highlights.getOrPut(h.articleId) { LinkedHashMap() }[h.blockIndex] = h
    }

    @Synchronized
    override fun deleteHighlight(articleId: String, blockIndex: Int) {
        highlights[articleId]?.remove(blockIndex)
    }
}
