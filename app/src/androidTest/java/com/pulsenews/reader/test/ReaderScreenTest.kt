package com.pulsenews.reader.test

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.View
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pulsenews.reader.R
import com.pulsenews.reader.ui.ReaderActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReaderScreenTest {
    private val targetApp get() = app()

    @Before
    fun setUp() {
        resetState(targetApp)
    }

    @Test
    fun readerRendersStoryAppliesOledThemeAndTogglesSaved() {
        val settings = targetApp.graph.settings
        settings.setReaderTheme("oled")
        settings.flushWrites()
        val item = story("reader-1", "Reader headline", summary = "Reader summary text")
        val intent = ReaderActivity.createIntent(targetApp, item, listOf(item))

        ActivityScenario.launch<ReaderActivity>(intent).use { scenario ->
            waitFor { scenario.onActivityText("Reader headline") != null }
            scenario.onActivity { activity ->
                val root = activity.findViewById<View>(R.id.reader_root)
                val background = root.background
                assertTrue(background is ColorDrawable)
                assertEquals(Color.BLACK, (background as ColorDrawable).color)
                activity.findViewById<View>(R.id.reader_save).performClick()
            }
            waitFor { settings.isSaved("reader-1") }
        }
        settings.flushWrites()
    }
}
