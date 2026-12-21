package com.pulsenews.reader

import android.content.Context
import com.pulsenews.reader.data.ArticleExtractor
import com.pulsenews.reader.data.Network
import com.pulsenews.reader.data.PulseDb
import com.pulsenews.reader.data.Repository
import com.pulsenews.reader.data.SettingsStore
import com.pulsenews.reader.job.RefreshJobService
import com.pulsenews.reader.notifications.WatchlistNotifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Simple, explicit dependency graph (no DI framework needed for this app). */
class AppGraph(context: Context) {
    val appContext: Context = context.applicationContext
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val db = PulseDb(appContext)
    val settings = SettingsStore(appContext, db)
    val network = Network()
    val extractor = ArticleExtractor(network)
    private val notifier = WatchlistNotifier(appContext)
    val repository = Repository(db, settings, network, scope).apply {
        watchListener = { stories ->
            if (settings.notificationsEnabled.value) notifier.notifyStories(stories)
        }
    }

    fun start() {
        repository.start()
        RefreshJobService.schedule(appContext)
    }
}
