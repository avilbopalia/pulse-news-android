package com.pulsenews.reader.data

import android.content.SharedPreferences
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Single ordered background writer for all mutable preference/SQLite persistence.
 *
 * UI code updates in-memory StateFlows immediately and queues durable writes here. Keeping one
 * executor guarantees read-state, saved-story, settings and permission writes land in the same
 * order they were requested and never block the main thread.
 */
object PrefsPersistence {
    private val writer = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "pulse-prefs").apply { isDaemon = true }
    }

    fun execute(block: () -> Unit) {
        writer.execute(block)
    }

    /**
     * Small preference edits use SharedPreferences.apply() directly: it updates the in-memory map
     * synchronously and hands the disk write to Android's QueuedWork, which flushes on activity stop.
     */
    fun applyPrefs(prefs: SharedPreferences, block: SharedPreferences.Editor.() -> Unit) {
        prefs.edit().apply(block).apply()
    }

    /** Blocks until all previously queued writes have run; intended for tests. */
    internal fun flush(timeoutSeconds: Long = 10) {
        writer.submit {}.get(timeoutSeconds, TimeUnit.SECONDS)
    }
}
