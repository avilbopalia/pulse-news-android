package com.pulsenews.reader.test

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pulsenews.reader.ui.MainActivity
import com.pulsenews.reader.ui.ReaderActivity
import com.pulsenews.reader.ui.SettingsActivity
import com.pulsenews.reader.ui.SourcesActivity
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

/**
 * Optional real-device screenshot helper. Skipped unless run with
 * `-Pandroid.testInstrumentationRunnerArguments.captureScreenshots=true`.
 */
@RunWith(AndroidJUnit4::class)
class ScreenshotCaptureTest {
    private val targetApp get() = app()

    @Before
    fun setUp() {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue("screenshot capture not requested", args.getString("captureScreenshots") == "true")
        resetState(targetApp)
    }

    @Test
    fun captureListingScreens() {
        val settings = targetApp.graph.settings
        settings.setSourceEnabled("bbc", true)
        settings.setSourceEnabled("guardian", true)
        settings.setSourceEnabled("aljazeera", true)
        val repo = targetApp.graph.repository
        repo.snapshot.value = listOf(
            story("a", "Cities rethink transport as commuter habits shift"),
            story("b", "New climate report charts faster ocean warming"),
            story("c", "Markets steady after central bank signals patience"),
            story("d", "Researchers map a faster path for battery charging"),
        )
        repo.initialized.value = true
        repo.settled.value = true
        repo.lastUpdated.value = System.currentTimeMillis()

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            waitFor { scenario.onActivityText("Cities rethink transport as commuter habits shift") != null }
            capture("01-main-feed.png")
        }

        val item = story("reader", "Markets steady after central bank signals patience",
            summary = "Investors weighed fresh guidance as trading resumed across major markets.")
        ActivityScenario.launch<ReaderActivity>(
            ReaderActivity.createIntent(targetApp, item, listOf(item))
        ).use { scenario ->
            waitFor { scenario.onActivityText(item.title) != null }
            capture("02-reader.png")
        }

        settings.addMute("crypto")
        settings.addWatch("climate")
        ActivityScenario.launch(SourcesActivity::class.java).use { scenario ->
            waitFor { scenario.onActivityText("3/${enabledCatalogCount()}") != null }
            capture("03-sources.png")
        }

        ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
            waitFor { scenario.onActivityText("appearance") != null }
            capture("04-settings.png")
        }
    }

    private fun capture(name: String) {
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        SystemClock.sleep(400)
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
            ?: error("Could not capture screenshot for $name")
        val dir = File(
            InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null),
            "screenshots",
        ).apply { mkdirs() }
        FileOutputStream(File(dir, name)).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bitmap.recycle()
    }
}
