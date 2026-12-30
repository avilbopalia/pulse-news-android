package com.pulsenews.reader.data

import android.content.ContentValues
import android.content.Context
import android.database.DatabaseUtils
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject

private const val DB_NAME = "pulse.db"
private const val MAX_CACHED_ARTICLES = 40
private const val MAX_READ_STORIES = 20_000

/** Offline store: feeds, parsed stories, read history, article bodies and highlights. */
class PulseDb(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DbSchema.VERSION), PulseStore {

    override fun onCreate(db: SQLiteDatabase) {
        DbSchema.create(db::execSQL)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        DbSchema.migrate(db::execSQL, oldVersion)
    }

    // ---------- Feeds ----------

    override fun loadFeeds(): Map<String, CachedFeed> {
        val out = LinkedHashMap<String, CachedFeed>()
        readableDatabase.query("feed_cache", null, null, null, null, null, null).use { c ->
            while (c.moveToNext()) {
                val id = c.getString(0)
                out[id] = CachedFeed(
                    sourceId = id,
                    health = FeedHealth(
                        sourceId = id,
                        fetchedAt = c.getLong(1),
                        ok = c.getInt(2) == 1,
                        code = c.getInt(3),
                        error = c.getString(4) ?: "",
                    ),
                    etag = c.getString(5) ?: "",
                    lastModified = c.getString(6) ?: "",
                    raw = c.getString(7) ?: "",
                    stories = StoryJson.listFromJson(c.getString(8)),
                )
            }
        }
        return out
    }

    override fun saveFeed(feed: CachedFeed) {
        val v = ContentValues().apply {
            put("source_id", feed.sourceId)
            put("fetched_at", feed.health.fetchedAt)
            put("ok", if (feed.health.ok) 1 else 0)
            put("code", feed.health.code)
            put("error", feed.health.error)
            put("etag", feed.etag)
            put("last_modified", feed.lastModified)
            put("raw", feed.raw)
            put("stories_json", StoryJson.listToJson(feed.stories))
        }
        writableDatabase.insertWithOnConflict("feed_cache", null, v, SQLiteDatabase.CONFLICT_REPLACE)
    }

    override fun updateHealth(health: FeedHealth) {
        val v = ContentValues().apply {
            put("fetched_at", health.fetchedAt)
            put("ok", if (health.ok) 1 else 0)
            put("code", health.code)
            put("error", health.error)
        }
        writableDatabase.update("feed_cache", v, "source_id = ?", arrayOf(health.sourceId))
    }

    // ---------- Read history ----------

    override fun loadReadIds(): Set<String> {
        val newestFirst = ArrayList<String>()
        readableDatabase.query(
            "read_stories", arrayOf("id"), null, null, null, null,
            "read_at DESC, id DESC", MAX_READ_STORIES.toString(),
        ).use { c ->
            while (c.moveToNext()) newestFirst.add(c.getString(0))
        }
        // Keep insertion order oldest -> newest so capReadHistory() drops the oldest IDs.
        return LinkedHashSet(newestFirst.asReversed())
    }

    override fun saveReadIds(ids: Collection<String>) {
        if (ids.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            val statement = db.compileStatement(
                "INSERT OR IGNORE INTO read_stories(id, read_at) VALUES(?, ?)"
            )
            val now = System.currentTimeMillis()
            try {
                ids.filter { it.isNotBlank() }.forEach { id ->
                    statement.clearBindings()
                    statement.bindString(1, id)
                    statement.bindLong(2, now)
                    statement.executeInsert()
                }
            } finally {
                statement.close()
            }
            val count = DatabaseUtils.longForQuery(db, "SELECT COUNT(*) FROM read_stories", null)
            if (count > MAX_READ_STORIES) {
                db.execSQL(
                    "DELETE FROM read_stories WHERE id NOT IN " +
                        "(SELECT id FROM read_stories ORDER BY read_at DESC, id DESC LIMIT $MAX_READ_STORIES)"
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    override fun deleteReadIds(ids: Collection<String>) {
        if (ids.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            ids.forEach { db.delete("read_stories", "id = ?", arrayOf(it)) }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    override fun clearReadIds() {
        writableDatabase.delete("read_stories", null, null)
    }

    // ---------- Article-read statistics ----------

    /** IDs already counted in reading statistics, separate from the read/triage state. */
    override fun loadStatReadIds(): Set<String> {
        val newestFirst = ArrayList<String>()
        readableDatabase.query(
            "article_stat_reads", arrayOf("id"), null, null, null, null,
            "read_at DESC, id DESC", MAX_READ_STORIES.toString(),
        ).use { c ->
            while (c.moveToNext()) newestFirst.add(c.getString(0))
        }
        return LinkedHashSet(newestFirst.asReversed())
    }

    override fun saveStatReadId(id: String) {
        if (id.isBlank()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            val values = ContentValues().apply {
                put("id", id)
                put("read_at", System.currentTimeMillis())
            }
            db.insertWithOnConflict("article_stat_reads", null, values, SQLiteDatabase.CONFLICT_REPLACE)
            val count = DatabaseUtils.longForQuery(db, "SELECT COUNT(*) FROM article_stat_reads", null)
            if (count > MAX_READ_STORIES) {
                db.execSQL(
                    "DELETE FROM article_stat_reads WHERE id NOT IN " +
                        "(SELECT id FROM article_stat_reads ORDER BY read_at DESC, id DESC LIMIT $MAX_READ_STORIES)"
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    // ---------- Articles ----------

    override fun getArticle(id: String): CachedArticle? {
        readableDatabase.query(
            "articles", arrayOf("id", "url", "title", "blocks_json", "fetched_at"),
            "id = ?", arrayOf(id), null, null, null
        ).use { c ->
            if (!c.moveToFirst()) return null
            return CachedArticle(
                id = c.getString(0),
                url = c.getString(1),
                title = c.getString(2),
                blocks = blocksFromJson(c.getString(3)),
                fetchedAt = c.getLong(4),
            )
        }
    }

    override fun putArticle(article: CachedArticle, keep: Set<String>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val v = ContentValues().apply {
                put("id", article.id)
                put("url", article.url)
                put("title", article.title)
                put("blocks_json", blocksToJson(article.blocks))
                put("fetched_at", article.fetchedAt)
            }
            db.insertWithOnConflict("articles", null, v, SQLiteDatabase.CONFLICT_REPLACE)
            val keepArgs = (keep + article.id).toTypedArray()
            val placeholders = keepArgs.joinToString(",") { "?" }
            db.delete(
                "articles",
                "id NOT IN (SELECT id FROM articles ORDER BY fetched_at DESC LIMIT $MAX_CACHED_ARTICLES) " +
                    "AND id NOT IN ($placeholders)",
                keepArgs,
            )
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    override fun clearArticles() {
        writableDatabase.delete("articles", null, null)
    }

    // ---------- Highlights ----------

    override fun getHighlights(articleId: String): Map<Int, Highlight> {
        val out = LinkedHashMap<Int, Highlight>()
        readableDatabase.query(
            "highlights", arrayOf("article_id", "block_idx", "text", "note", "created_at"),
            "article_id = ?", arrayOf(articleId), null, null, "block_idx ASC"
        ).use { c ->
            while (c.moveToNext()) {
                val h = Highlight(c.getString(0), c.getInt(1), c.getString(2), c.getString(3) ?: "", c.getLong(4))
                out[h.blockIndex] = h
            }
        }
        return out
    }

    override fun putHighlight(h: Highlight) {
        val v = ContentValues().apply {
            put("article_id", h.articleId)
            put("block_idx", h.blockIndex)
            put("text", h.text)
            put("note", h.note)
            put("created_at", h.createdAt)
        }
        writableDatabase.insertWithOnConflict("highlights", null, v, SQLiteDatabase.CONFLICT_REPLACE)
    }

    override fun deleteHighlight(articleId: String, blockIndex: Int) {
        writableDatabase.delete(
            "highlights", "article_id = ? AND block_idx = ?",
            arrayOf(articleId, blockIndex.toString())
        )
    }

    companion object {
        fun blocksToJson(blocks: List<ArticleBlock>): String {
            val a = JSONArray()
            blocks.forEach { b ->
                a.put(JSONObject().apply {
                    put("t", b.type)
                    put("x", b.text)
                    put("u", b.imageUrl)
                    put("c", b.caption)
                })
            }
            return a.toString()
        }

        fun blocksFromJson(text: String?): List<ArticleBlock> {
            if (text.isNullOrBlank()) return emptyList()
            return try {
                val a = JSONArray(text)
                buildList {
                    for (i in 0 until a.length()) {
                        val o = a.optJSONObject(i) ?: continue
                        add(
                            ArticleBlock(
                                type = o.optInt("t"),
                                text = o.optString("x"),
                                imageUrl = o.optString("u"),
                                caption = o.optString("c"),
                            )
                        )
                    }
                }
            } catch (e: Exception) {
                com.pulsenews.reader.util.Diagnostics.warn("Database", "discarding malformed article blocks", e)
                emptyList()
            }
        }
    }
}
