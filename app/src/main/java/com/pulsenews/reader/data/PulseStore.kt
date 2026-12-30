package com.pulsenews.reader.data

/** Storage boundary used by settings, refresh and reader code; [PulseDb] is the production store. */
interface PulseStore {
    fun loadFeeds(): Map<String, CachedFeed>
    fun saveFeed(feed: CachedFeed)
    fun updateHealth(health: FeedHealth)

    fun loadReadIds(): Set<String>
    fun saveReadIds(ids: Collection<String>)
    fun deleteReadIds(ids: Collection<String>)
    fun clearReadIds()

    fun loadStatReadIds(): Set<String>
    fun saveStatReadId(id: String)

    fun getArticle(id: String): CachedArticle?
    fun putArticle(article: CachedArticle, keep: Set<String> = emptySet())
    fun clearArticles()

    fun getHighlights(articleId: String): Map<Int, Highlight>
    fun putHighlight(h: Highlight)
    fun deleteHighlight(articleId: String, blockIndex: Int)
}
