package com.pulsenews.reader.data

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.sql.Connection
import java.sql.DriverManager

/** Runs the exact production create/upgrade SQL against a pure-JVM SQLite database. */
class PersistenceMigrationTest {
    private lateinit var file: File
    private lateinit var connection: Connection

    @Before
    fun setUp() {
        file = Files.createTempFile("pulse-db-", ".db").toFile()
        connection = DriverManager.getConnection("jdbc:sqlite:${file.absolutePath}")
    }

    @After
    fun tearDown() {
        connection.close()
        file.delete()
    }

    private fun exec(sql: String) {
        connection.createStatement().use { it.execute(sql) }
    }

    private fun tables(): Set<String> =
        connection.createStatement().use { statement ->
            statement.executeQuery("SELECT name FROM sqlite_master WHERE type='table'").use { rows ->
                buildSet { while (rows.next()) add(rows.getString(1)) }
            }
        }

    private fun userVersion(): Int =
        connection.createStatement().use { statement ->
            statement.executeQuery("PRAGMA user_version").use { rows ->
                rows.next()
                rows.getInt(1)
            }
        }

    private fun createLegacy(version: Int) {
        val statements = when (version) {
            1 -> DbSchema.CREATE_STATEMENTS.take(3)
            2 -> DbSchema.CREATE_STATEMENTS.take(4)
            else -> error("unsupported legacy version $version")
        }
        statements.forEach(::exec)
        exec("INSERT INTO feed_cache(source_id, fetched_at, ok, code, error, stories_json) VALUES('bbc', 123, 1, 200, '', '[]')")
        exec("INSERT INTO articles(id, url, title, blocks_json, fetched_at) VALUES('article-1', 'https://example.com/1', 'Kept article', '[]', 55)")
        exec("INSERT INTO highlights(article_id, block_idx, text, note, created_at) VALUES('article-1', 0, 'Kept note', 'note', 66)")
        if (version == 2) {
            exec("INSERT INTO read_stories(id, read_at) VALUES('legacy-read', 100)")
        }
        exec("PRAGMA user_version = $version")
    }

    private fun migrate() {
        val oldVersion = userVersion()
        DbSchema.migrate(::exec, oldVersion)
        exec("PRAGMA user_version = ${DbSchema.VERSION}")
    }

    private fun count(sql: String): Int =
        connection.createStatement().use { statement ->
            statement.executeQuery(sql).use { rows ->
                rows.next()
                rows.getInt(1)
            }
        }

    @Test
    fun migratesVersionOneDatabaseAndPreservesExistingData() {
        createLegacy(version = 1)
        migrate()

        assertEquals(DbSchema.VERSION, userVersion())
        assertTrue(tables().containsAll(setOf("feed_cache", "articles", "highlights", "read_stories", "article_stat_reads")))
        assertEquals(1, count("SELECT COUNT(*) FROM feed_cache WHERE source_id = 'bbc' AND fetched_at = 123"))
        assertEquals(1, count("SELECT COUNT(*) FROM articles WHERE id = 'article-1' AND title = 'Kept article'"))
        assertEquals(1, count("SELECT COUNT(*) FROM highlights WHERE article_id = 'article-1' AND note = 'note'"))
        assertEquals(0, count("SELECT COUNT(*) FROM read_stories"))
        assertEquals(0, count("SELECT COUNT(*) FROM article_stat_reads"))

        exec("INSERT INTO read_stories(id, read_at) VALUES('new-read', 200)")
        exec("INSERT INTO article_stat_reads(id, read_at) VALUES('new-stat', 300)")
        assertEquals(1, count("SELECT COUNT(*) FROM read_stories WHERE id = 'new-read'"))
        assertEquals(1, count("SELECT COUNT(*) FROM article_stat_reads WHERE id = 'new-stat'"))
    }

    @Test
    fun migratesVersionTwoReadHistoryWithoutLosingIds() {
        createLegacy(version = 2)
        migrate()

        assertEquals(DbSchema.VERSION, userVersion())
        assertTrue(tables().contains("article_stat_reads"))
        assertEquals(1, count("SELECT COUNT(*) FROM read_stories WHERE id = 'legacy-read'"))
        assertEquals(0, count("SELECT COUNT(*) FROM article_stat_reads"))
        assertEquals(1, count("SELECT COUNT(*) FROM articles WHERE id = 'article-1'"))
    }

    @Test
    fun freshDatabaseCreatesEveryTableAtVersionThree() {
        DbSchema.create(::exec)
        exec("PRAGMA user_version = ${DbSchema.VERSION}")

        assertEquals(DbSchema.VERSION, userVersion())
        assertEquals(
            setOf("feed_cache", "articles", "highlights", "read_stories", "article_stat_reads"),
            tables(),
        )
        exec("INSERT INTO read_stories(id, read_at) VALUES('a', 1)")
        exec("DELETE FROM read_stories WHERE id = 'a'")
        assertEquals(0, count("SELECT COUNT(*) FROM read_stories"))
    }
}
