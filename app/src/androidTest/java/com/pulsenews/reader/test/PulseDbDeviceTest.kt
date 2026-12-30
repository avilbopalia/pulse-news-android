package com.pulsenews.reader.test

import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.pulsenews.reader.data.DbSchema
import com.pulsenews.reader.data.PulseDb
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4

/** Exercises real Android SQLite / SQLiteOpenHelper behavior on a device or emulator. */
@RunWith(AndroidJUnit4::class)
class PulseDbDeviceTest {
    private val context get() = ApplicationProvider.getApplicationContext<android.content.Context>()
    private var pulseDb: PulseDb? = null

    @Before
    fun setUp() {
        com.pulsenews.reader.test.app().graph.db.close()
        context.deleteDatabase(DB_NAME)
    }

    @After
    fun tearDown() {
        pulseDb?.close()
        context.deleteDatabase(DB_NAME)
    }

    @Test
    fun androidSqliteUpgradeFromV1AndStatReadsPersistenceAndEviction() {
        val file = context.getDatabasePath(DB_NAME)
        file.parentFile?.mkdirs()
        val legacy = SQLiteDatabase.openOrCreateDatabase(file, null)
        DbSchema.CREATE_STATEMENTS.take(3).forEach(legacy::execSQL)
        legacy.execSQL(
            "INSERT INTO articles(id, url, title, blocks_json, fetched_at) VALUES('kept', 'https://example.com', 'Kept', '[]', 1)"
        )
        legacy.version = 1
        legacy.close()

        val db = PulseDb(context).also { pulseDb = it }
        val sql = db.writableDatabase
        assertEquals(DbSchema.VERSION, sql.version)
        assertEquals("Kept", db.getArticle("kept")?.title)

        db.saveStatReadId("stat-a")
        db.saveStatReadId("stat-b")
        db.saveStatReadId("stat-a")
        assertEquals(setOf("stat-a", "stat-b"), db.loadStatReadIds())

        sql.beginTransaction()
        try {
            val stmt = sql.compileStatement("INSERT OR REPLACE INTO article_stat_reads(id, read_at) VALUES(?, ?)")
            for (i in 1..20_000) {
                stmt.clearBindings()
                stmt.bindString(1, "old-$i")
                stmt.bindLong(2, i.toLong())
                stmt.executeInsert()
            }
            stmt.close()
            sql.setTransactionSuccessful()
        } finally {
            sql.endTransaction()
        }
        db.saveStatReadId("overflow")
        val loaded = db.loadStatReadIds()
        assertEquals(20_000, loaded.size)
        assertTrue(loaded.contains("overflow"))
        assertTrue(loaded.contains("old-20000"))
    }

    private companion object {
        const val DB_NAME = "pulse.db"
    }
}
