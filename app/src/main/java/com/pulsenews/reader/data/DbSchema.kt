package com.pulsenews.reader.data

/**
 * Canonical SQLite schema and upgrade path. Kept independent of Android's SQLiteOpenHelper so
 * pure-JVM migration tests can execute the exact production SQL.
 */
object DbSchema {
    const val VERSION = 3

    const val READ_STORIES_DDL = """
        CREATE TABLE read_stories (
            id TEXT PRIMARY KEY,
            read_at INTEGER NOT NULL
        )
    """

    const val STAT_READS_DDL = """
        CREATE TABLE article_stat_reads (
            id TEXT PRIMARY KEY,
            read_at INTEGER NOT NULL
        )
    """

    val CREATE_STATEMENTS: List<String> = listOf(
        """CREATE TABLE feed_cache (
            source_id TEXT PRIMARY KEY,
            fetched_at INTEGER NOT NULL DEFAULT 0,
            ok INTEGER NOT NULL DEFAULT 0,
            code INTEGER NOT NULL DEFAULT 0,
            error TEXT NOT NULL DEFAULT '',
            etag TEXT NOT NULL DEFAULT '',
            last_modified TEXT NOT NULL DEFAULT '',
            raw TEXT NOT NULL DEFAULT '',
            stories_json TEXT NOT NULL DEFAULT ''
        )""".trimIndent(),
        """CREATE TABLE articles (
            id TEXT PRIMARY KEY,
            url TEXT NOT NULL,
            title TEXT NOT NULL,
            blocks_json TEXT NOT NULL,
            fetched_at INTEGER NOT NULL
        )""".trimIndent(),
        """CREATE TABLE highlights (
            article_id TEXT NOT NULL,
            block_idx INTEGER NOT NULL,
            text TEXT NOT NULL,
            note TEXT NOT NULL DEFAULT '',
            created_at INTEGER NOT NULL,
            PRIMARY KEY (article_id, block_idx)
        )""".trimIndent(),
        READ_STORIES_DDL,
        STAT_READS_DDL,
    )

    val UPGRADE_STATEMENTS: List<Pair<Int, String>> = listOf(
        2 to READ_STORIES_DDL,
        3 to STAT_READS_DDL,
    )

    fun create(exec: (String) -> Unit) {
        CREATE_STATEMENTS.forEach(exec)
    }

    fun migrate(exec: (String) -> Unit, oldVersion: Int) {
        UPGRADE_STATEMENTS.forEach { (version, sql) ->
            if (oldVersion < version) exec(sql)
        }
    }
}
