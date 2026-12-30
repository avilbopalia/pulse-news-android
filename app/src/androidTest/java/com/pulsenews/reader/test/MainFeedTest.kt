package com.pulsenews.reader.test

import android.widget.EditText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pulsenews.reader.R
import com.pulsenews.reader.ui.MainActivity
import com.pulsenews.reader.ui.SourcesActivity
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.core.app.ActivityScenario

@RunWith(AndroidJUnit4::class)
class MainFeedTest {
    private val targetApp get() = app()

    @Before
    fun setUp() {
        resetState(targetApp)
    }

    @Test
    fun showsCachedFeedFiltersSearchAndMarksPageRead() {
        val first = story("a", "First headline")
        val second = story("b", "Second headline")
        val repo = targetApp.graph.repository
        repo.snapshot.value = listOf(first, second)
        repo.initialized.value = true
        repo.settled.value = true
        repo.lastUpdated.value = System.currentTimeMillis()

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            waitFor { scenario.onActivityText("First headline") != null }
            waitFor { scenario.onActivityText("Second headline") != null }

            scenario.onActivity { activity ->
                activity.findViewById<android.view.View>(R.id.btn_search).performClick()
            }
            waitFor {
                var visible = false
                scenario.onActivity { activity ->
                    visible = activity.findViewById<EditText>(R.id.search_input).isShown
                }
                visible
            }
            scenario.onActivity { activity ->
                activity.findViewById<EditText>(R.id.search_input).setText("Second")
            }
            waitFor { scenario.onActivityText("First headline") == null && scenario.onActivityText("Second headline") != null }

            scenario.onActivity { it.findViewById<android.view.View>(R.id.btn_close_search).performClick() }
            waitFor { scenario.onActivityText("First headline") != null }

            scenario.onActivity { it.findViewById<android.view.View>(R.id.btn_mark_all).performClick() }
            waitFor {
                targetApp.graph.settings.readIds.value.containsAll(setOf("a", "b"))
            }
            assertTrue(targetApp.graph.settings.isRead("a"))
            assertTrue(targetApp.graph.settings.isRead("b"))
        }
    }

    @Test
    fun emptyFeedOffersSourcesAction() {
        val repo = targetApp.graph.repository
        repo.initialized.value = true
        repo.settled.value = true

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            waitFor { scenario.onActivityText(targetApp.getString(R.string.no_sources)) != null }
            assertNotNull(scenario.onActivityText(targetApp.getString(R.string.no_sources)))
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            val monitor = instrumentation.addMonitor(SourcesActivity::class.java.name, null, false)
            try {
                scenario.onActivity { activity ->
                    activity.findViewById<android.view.View>(R.id.btn_sources).performClick()
                }
                val opened = instrumentation.waitForMonitorWithTimeout(monitor, 5_000)
                assertNotNull(opened)
                opened?.finish()
            } finally {
                instrumentation.removeMonitor(monitor)
            }
        }
    }
}
