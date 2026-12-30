package com.pulsenews.reader.data

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pulsenews.reader.notifications.WatchlistNotifier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@ConscryptMode(ConscryptMode.Mode.OFF)
class RepositoryTest {
    private lateinit var context: Context
    private lateinit var db: FakePulseStore
    private lateinit var prefs: android.content.SharedPreferences
    private val scopes = mutableListOf<CoroutineScope>()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        PrefsPersistence.flush()
        prefs = context.getSharedPreferences("pulse_prefs", Context.MODE_PRIVATE)
        prefs.edit().clear().putStringSet("enabled_sources", setOf("bbc")).putInt("source_version", 5).commit()
        db = FakePulseStore()
    }

    @After
    fun tearDown() {
        scopes.forEach { it.cancel() }
        PrefsPersistence.flush()
        prefs.edit().clear().commit()
    }

    private fun scope(): CoroutineScope =
        CoroutineScope(Dispatchers.Unconfined + SupervisorJob()).also { scopes += it }

    private fun rss(title: String, link: String): String = """
        <rss version="2.0"><channel><item>
          <title>$title</title><link>$link</link>
          <description>Summary for $title</description>
        </item></channel></rss>
    """.trimIndent()

    private class FakeNetwork(
        private val body: String,
        private val gate: CompletableDeferred<Unit>? = null,
    ) : Network() {
        val requests = CopyOnWriteArrayList<String>()
        override suspend fun get(
            url: String,
            headers: Map<String, String>,
            etag: String,
            lastModified: String,
        ): HttpResult {
            requests += url
            gate?.await()
            return HttpResult(code = 200, body = body)
        }
    }

    @Test
    fun concurrentRefreshRequestsCoalesceIntoOneQueuedRun() = runBlocking {
        val settings = SettingsStore(context, db)
        val gate = CompletableDeferred<Unit>()
        val network = FakeNetwork(rss("AI launch event", "https://example.com/ai-launch"), gate)
        val repository = Repository(db, settings, network, scope())
        repository.ensureLoaded()

        repository.refresh(manual = true)
        withTimeout(5_000) {
            while (network.requests.isEmpty()) delay(10)
        }
        // Both calls arrive while the first refresh is still in flight and share one rerun.
        repository.refresh(manual = true)
        repository.refresh(manual = true)
        gate.complete(Unit)

        withTimeout(5_000) {
            while (network.requests.size < 2 || repository.refreshing.value) delay(10)
        }
        delay(100)
        assertEquals(2, network.requests.size)
        assertEquals(setOf("bbc"), repository.health.value.keys)
        assertEquals(1, repository.snapshot.value.size)
        settings.flushWrites()
    }

    @Test
    fun watchlistNotifiesOnlyNewMatchingStories() = runBlocking {
        val settings = SettingsStore(context, db)
        settings.addWatch("launch")
        val network = FakeNetwork(rss("AI launch event", "https://example.com/ai-launch"))
        val repository = Repository(db, settings, network, scope())
        val hits = mutableListOf<List<Story>>()
        repository.watchListener = { hits += it }

        repository.ensureLoaded()
        repository.refreshNow(manual = true)
        assertEquals(1, hits.size)
        assertEquals("AI launch event", hits.single().single().title)
        assertTrue(settings.watchAlerted.value.contains("https://example.com/ai-launch"))

        repository.refreshNow(manual = true)
        assertEquals(1, hits.size)
        settings.flushWrites()
    }

    @Test
    fun refreshCancellationIsNotStoredAsFeedFailureOrLogged() = runBlocking {
        val settings = SettingsStore(context, db)
        val network = object : Network() {
            override suspend fun get(
                url: String,
                headers: Map<String, String>,
                etag: String,
                lastModified: String,
            ): HttpResult = throw CancellationException("cancelled")
        }
        val repository = Repository(db, settings, network, scope())
        try {
            repository.refreshNow(manual = true)
            fail("expected cancellation")
        } catch (_: CancellationException) {
            // Expected: cancelled work must not become a persisted feed failure.
        }
        assertTrue(db.loadFeeds().isEmpty())
        assertTrue(!repository.refreshing.value)
    }

    @Test
    fun notifierCreatesChannelAndPostsWhenPermissionAllows() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val manager = app.getSystemService(NotificationManager::class.java)
        manager.cancelAll()

        val notifier = WatchlistNotifier(app)
        val story = Story(
            id = "n1",
            title = "Watchlist hit",
            url = "https://example.com/n1",
            src = "BBC",
            srcId = "bbc",
            cat = "world",
        )
        notifier.notifyStories(listOf(story))

        assertEquals(1, shadowOf(manager).allNotifications.size)
        val channel = manager.getNotificationChannel(WatchlistNotifier.CHANNEL_ID)
        assertEquals(WatchlistNotifier.CHANNEL_ID, channel.id)
    }
}
