package com.pulsenews.reader.test

import android.app.Activity
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.pulsenews.reader.PulseApp
import com.pulsenews.reader.data.NewsSources
import com.pulsenews.reader.data.PrefsPersistence
import com.pulsenews.reader.data.Story
import kotlinx.coroutines.runBlocking

internal fun app(): PulseApp = ApplicationProvider.getApplicationContext()

internal fun resetState(app: PulseApp) {
    val settings = app.graph.settings
    PrefsPersistence.flush()
    settings.enabledSources.value.toList().forEach { settings.setSourceEnabled(it, false) }
    settings.srcPrio.value.toList().forEach { settings.togglePriority(it) }
    settings.mutes.value.toList().forEach { settings.removeMute(it) }
    settings.watches.value.toList().forEach { settings.removeWatch(it) }
    settings.customFeeds.value.toList().forEach { settings.removeCustomFeed(it) }
    settings.restoreSaved(emptyList())
    settings.clearRead()
    settings.setCategory("all")
    settings.setSort("hot")
    settings.setLayout(0)
    settings.setUnreadOnly(false)
    settings.setMuffleMuted(false)
    settings.setFontSize(1)
    settings.setReaderFont("sans")
    settings.setReaderTheme("auto")
    settings.setNotificationsEnabled(true)
    settings.setAutoReadOnScroll(false)
    settings.setAppTheme("system")
    PulseApp.applyNightMode("system")
    PrefsPersistence.flush()
    app.graph.db.clearArticles()
    val repo = app.graph.repository
    // Mark repository cache loaded before launching activities so MainActivity.onResume never
    // triggers a live network refresh over a test fixture.
    runBlocking { repo.ensureLoaded() }
    repo.snapshot.value = emptyList()
    repo.live.value = emptyList()
    repo.pending.value = false
    repo.refreshing.value = false
    repo.initialized.value = false
    repo.settled.value = false
    repo.health.value = emptyMap()
    repo.lastUpdated.value = 0L
    PrefsPersistence.flush()
}

internal fun story(
    id: String = "story-1",
    title: String = "Story one",
    url: String = "https://example.com/$id",
    summary: String = "Summary preview",
) = Story(
    id = id,
    title = title,
    url = url,
    src = "BBC",
    srcId = "bbc",
    cat = "world",
    summary = summary,
    key = title.lowercase(),
    w = 1.0,
    time = System.currentTimeMillis(),
)

internal fun waitFor(timeoutMs: Long = 5_000, condition: () -> Boolean) {
    val deadline = SystemClock.uptimeMillis() + timeoutMs
    while (SystemClock.uptimeMillis() < deadline) {
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        if (condition()) return
        SystemClock.sleep(25)
    }
    InstrumentationRegistry.getInstrumentation().waitForIdleSync()
    if (!condition()) throw AssertionError("Condition not met within ${timeoutMs}ms")
}

internal fun Activity.findText(text: String): TextView? =
    (window.decorView as ViewGroup).findTextRecursive(text)

private fun ViewGroup.findTextRecursive(text: String): TextView? {
    for (i in 0 until childCount) {
        val child = getChildAt(i)
        if (child.visibility != View.VISIBLE) continue
        if (child is TextView && child.text?.toString() == text) return child
        if (child is ViewGroup) child.findTextRecursive(text)?.let { return it }
    }
    return null
}

internal fun enabledCatalogCount() = NewsSources.ALL.size

internal fun ActivityScenario<*>.onActivityText(text: String): TextView? {
    var result: TextView? = null
    onActivity { activity ->
        result = (activity as Activity).findText(text)
    }
    return result
}

internal fun Activity.clickText(text: String) {
    var view: View? = findText(text) ?: throw AssertionError("No visible text: $text")
    while (view != null && !view.isClickable) view = view.parent as? View
    (view ?: throw AssertionError("No clickable ancestor for: $text")).performClick()
}
