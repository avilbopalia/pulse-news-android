package com.pulsenews.reader.test

import android.view.View
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pulsenews.reader.R
import com.pulsenews.reader.ui.SettingsActivity
import com.pulsenews.reader.ui.SourcesActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SourcesAndSettingsTest {
    private val targetApp get() = app()

    @Before
    fun setUp() {
        resetState(targetApp)
    }

    @Test
    fun sourcesShowsCountUpdatesMutesAndFinishes() {
        val settings = targetApp.graph.settings
        settings.setSourceEnabled("bbc", true)

        ActivityScenario.launch(SourcesActivity::class.java).use { scenario ->
            waitFor {
                scenario.onActivityText("1/${enabledCatalogCount()}") != null
            }
            settings.addMute("crypto")
            waitFor { scenario.onActivityText("🔕 crypto") != null }

            scenario.onActivity { it.findViewById<View>(R.id.sources_back).performClick() }
            waitFor(timeoutMs = 2_000) { scenario.state == Lifecycle.State.DESTROYED }
        }
    }

    @Test
    fun settingsRendersAllSectionsAndClearsReadState() {
        val settings = targetApp.graph.settings
        settings.markRead("read-me")
        assertTrue(settings.isRead("read-me"))

        ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
            waitFor { scenario.onActivityText(targetApp.getString(R.string.appearance)) != null }
            assertNotNull(scenario.onActivityText(targetApp.getString(R.string.notifications)))
            assertNotNull(scenario.onActivityText(targetApp.getString(R.string.storage)))
            assertNotNull(scenario.onActivityText(targetApp.getString(R.string.about)))

            scenario.onActivity { activity ->
                activity.clickText(targetApp.getString(R.string.clear_read))
            }
            waitFor { !settings.isRead("read-me") }
        }
    }

    @Test
    fun oledThemeIsAppliedBeforeContentIsInflated() {
        val settings = targetApp.graph.settings
        settings.setAppTheme("oled")

        ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
            waitFor { scenario.onActivityText(targetApp.getString(R.string.appearance)) != null }
            scenario.onActivity { activity ->
                val value = android.util.TypedValue()
                assertTrue(activity.theme.resolveAttribute(android.R.attr.colorBackground, value, true))
                val resolved = if (value.resourceId != 0) {
                    ContextCompat.getColor(activity, value.resourceId)
                } else value.data
                assertEquals(ContextCompat.getColor(activity, R.color.oled_background), resolved)
            }
        }
    }
}
