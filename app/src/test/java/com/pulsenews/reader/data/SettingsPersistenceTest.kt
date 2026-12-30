package com.pulsenews.reader.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pulsenews.reader.util.DiagnosticEvent
import com.pulsenews.reader.util.DiagnosticSink
import com.pulsenews.reader.util.Diagnostics
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@ConscryptMode(ConscryptMode.Mode.OFF)
class SettingsPersistenceTest {
    private lateinit var context: Context
    private lateinit var db: FakePulseStore
    private lateinit var prefs: android.content.SharedPreferences

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        // PulseApp creates an AppGraph (and queues its initial preference writes) when
        // Robolectric starts the test application; drain those before arranging prefs.
        PrefsPersistence.flush()
        prefs = context.getSharedPreferences("pulse_prefs", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        db = FakePulseStore()
    }

    @After
    fun tearDown() {
        PrefsPersistence.flush()
        prefs.edit().clear().commit()
    }

    @Test
    fun hydratesLegacyReadIdsAndCountsExistingReadArticlesOnlyOnce() {
        prefs.edit()
            .putString("read_ids", """["legacy"]""")
            .putString(
                "read_stats",
                """{"day":"2026-12-20","count":2,"hist":[0,0,0,0,0,0,2]}""",
            )
            .commit()
        val settings = SettingsStore(context, db)
        assertTrue(settings.isRead("legacy"))

        db.saveReadIds(setOf("db-only"))
        settings.hydrateReadIds(setOf("db-only"), setOf("already-counted"))
        assertTrue(settings.isRead("legacy"))
        assertTrue(settings.isRead("db-only"))

        val now = LocalDate.of(2026, 12, 20)
            .atTime(12, 0)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
        settings.recordArticleRead("legacy", now)
        assertEquals(3, settings.readStats.value.count)
        assertEquals(listOf(0, 0, 0, 0, 0, 0, 3), settings.readStats.value.hist)

        // Same article and an ID already counted before hydration must not increment stats.
        settings.recordArticleRead("legacy", now)
        settings.recordArticleRead("already-counted", now)
        assertEquals(3, settings.readStats.value.count)

        settings.recordArticleRead("fresh", now)
        assertEquals(4, settings.readStats.value.count)
        assertTrue(settings.isRead("fresh"))

        settings.flushWrites()
        val statIds = db.loadStatReadIds()
        assertFalse(statIds.contains("already-counted"))
        assertTrue(statIds.containsAll(setOf("legacy", "fresh")))
        assertTrue(db.loadReadIds().containsAll(setOf("legacy", "db-only", "fresh")))
    }

    @Test
    fun allMutableSettingsPersistInOrderAcrossReloads() {
        val settings = SettingsStore(context, db)
        settings.setSourceEnabled("bbc", false)
        settings.addMute("  Chip  ")
        settings.addWatch("AI")
        settings.addCustomFeed("https://example.com/rss")
        settings.togglePriority("guardian")
        settings.setCategory("tech")
        settings.setLayout(2)
        settings.setFontSize(2)
        settings.setAutoReadOnScroll(true)
        settings.setAppTheme("oled")
        settings.toggleSaved(
            Story(
                id = "saved-1",
                title = "Saved",
                url = "https://example.com/saved",
                src = "BBC",
                srcId = "bbc",
                cat = "world",
            ),
        )
        settings.incArtFetches()
        settings.flushWrites()

        val reloaded = SettingsStore(context, db)
        assertFalse(reloaded.enabledSources.value.contains("bbc"))
        assertEquals(listOf("chip"), reloaded.mutes.value)
        assertEquals(listOf("ai"), reloaded.watches.value)
        assertEquals(listOf("https://example.com/rss"), reloaded.customFeeds.value)
        assertEquals(listOf("guardian"), reloaded.srcPrio.value)
        assertEquals("tech", reloaded.ncat.value)
        assertEquals(2, reloaded.layout.value)
        assertEquals(2, reloaded.fontSize.value)
        assertTrue(reloaded.autoReadOnScroll.value)
        assertEquals("oled", reloaded.appTheme.value)
        assertEquals(1, reloaded.artFetches.value)
        assertTrue(reloaded.isSaved("saved-1"))
    }

    @Test
    fun rereadingAfterUnreadOrClearMarksReadAgainWithoutDoubleCountingStats() {
        val settings = SettingsStore(context, db)
        val now = LocalDate.of(2026, 12, 20)
            .atTime(12, 0)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

        settings.recordArticleRead("article", now)
        assertEquals(1, settings.readStats.value.count)
        settings.markUnread("article")
        assertFalse(settings.isRead("article"))
        settings.recordArticleRead("article", now)
        assertTrue(settings.isRead("article"))
        assertEquals(1, settings.readStats.value.count)

        settings.clearRead()
        assertFalse(settings.isRead("article"))
        settings.recordArticleRead("article", now)
        assertTrue(settings.isRead("article"))
        assertEquals(1, settings.readStats.value.count)
        settings.flushWrites()
        assertTrue(db.loadReadIds().contains("article"))
    }

    @Test
    fun tinyScalarAndSetEditsUpdateSharedPrefsMemoryImmediately() {
        val settings = SettingsStore(context, db)
        settings.setCategory("tech")
        settings.setUnreadOnly(true)
        settings.setFontSize(2)
        settings.setSourceEnabled("bbc", false)
        settings.incArtFetches()

        assertEquals("tech", prefs.getString("ncat", null))
        assertTrue(prefs.getBoolean("unread_only", false))
        assertEquals(2, prefs.getInt("font_size", 1))
        assertFalse(prefs.getStringSet("enabled_sources", emptySet())?.contains("bbc") != false)
        assertEquals(1, prefs.getInt("art_fetches", 0))
    }

    @Test
    fun malformedPreferencesAreDiscardedAndDiagnosed() {
        val events = mutableListOf<DiagnosticEvent>()
        val original = Diagnostics.sink
        Diagnostics.sink = DiagnosticSink { events += it }
        try {
            prefs.edit()
                .putString("mutes", "{not-json")
                .putString("watches", "not-a-list")
                .putString("read_stats", "{broken")
                .commit()
            val settings = SettingsStore(context, db)

            assertTrue(settings.mutes.value.isEmpty())
            assertTrue(settings.watches.value.isEmpty())
            assertEquals(ReadStats(), settings.readStats.value)
            assertTrue(events.any { it.tag == "Settings" && it.message.contains("malformed list") })
            assertTrue(events.any { it.tag == "Settings" && it.message.contains("malformed read stats") })
        } finally {
            Diagnostics.sink = original
        }
    }

    @Test
    fun missingSourceVersionEnablesNewFeedsWithoutDroppingUserChoices() {
        prefs.edit()
            .putStringSet("enabled_sources", setOf("bbc", "unknown-source"))
            .putInt("source_version", 1)
            .putString("read_ids", """["kept"]""")
            .commit()
        val settings = SettingsStore(context, db)

        assertTrue(settings.enabledSources.value.containsAll(NewsSources.ADDED_IN_V2))
        assertTrue(settings.enabledSources.value.containsAll(NewsSources.ADDED_IN_V3))
        assertTrue(settings.enabledSources.value.containsAll(NewsSources.ADDED_IN_V4))
        assertTrue(settings.enabledSources.value.containsAll(NewsSources.ADDED_IN_V5))
        assertFalse(settings.enabledSources.value.contains("unknown-source"))
        assertTrue(settings.isRead("kept"))
    }
}
