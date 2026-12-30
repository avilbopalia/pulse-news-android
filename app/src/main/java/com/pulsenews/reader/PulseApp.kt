package com.pulsenews.reader

import android.app.Application
import android.content.res.Configuration
import android.content.res.Resources
import androidx.appcompat.app.AppCompatDelegate

class PulseApp : Application() {
    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        graph = AppGraph(this)
        applyNightMode(graph.settings.appTheme.value)
        // Unit/instrumentation tests drive the graph explicitly so background HTTP/database
        // work does not leak across Robolectric or device UI tests.
        if (!skipGraphStart && System.getProperty("pulse.test") != "true") graph.start()
    }

    companion object {
        /** Set by [com.pulsenews.reader.test.PulseTestRunner] before the app is created. */
        @Volatile
        var skipGraphStart: Boolean = false

        fun applyNightMode(theme: String) {
            AppCompatDelegate.setDefaultNightMode(
                when (theme) {
                    "light", "flexoki" -> AppCompatDelegate.MODE_NIGHT_NO
                    "dark", "oled" -> AppCompatDelegate.MODE_NIGHT_YES
                    else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                }
            )
        }

        /** Whether [theme] will render with dark resources on this device right now. */
        fun resolvesToNight(theme: String): Boolean = when (theme) {
            "light", "flexoki" -> false
            "dark", "oled" -> true
            else -> (Resources.getSystem().configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        }
    }
}
