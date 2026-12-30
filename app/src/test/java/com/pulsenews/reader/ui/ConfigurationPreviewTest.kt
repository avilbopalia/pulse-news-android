package com.pulsenews.reader.ui

import android.content.res.Configuration
import android.view.View
import android.widget.LinearLayout
import androidx.test.core.app.ApplicationProvider
import com.pulsenews.reader.PulseApp
import com.pulsenews.reader.R
import com.pulsenews.reader.data.PrefsPersistence
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

/**
 * Previews the main screens across the Play/device configuration matrix without requiring a
 * device: compact phone, default phone, tablet, RTL, dark, OLED and high text scale.
 */
@Suppress("DEPRECATION")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@ConscryptMode(ConscryptMode.Mode.OFF)
class ConfigurationPreviewTest {
    private lateinit var app: PulseApp
    private val openControllers = mutableListOf<ActivityController<*>>()

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        val settings = app.graph.settings
        settings.setSourceEnabled("bbc", false)
        settings.enabledSources.value.toList().forEach { settings.setSourceEnabled(it, false) }
        app.graph.repository.snapshot.value = emptyList()
        app.graph.repository.initialized.value = true
        app.graph.repository.settled.value = true
    }

    @After
    fun tearDown() {
        closeOpenControllers()
        val settings = app.graph.settings
        settings.setAppTheme("system")
        PulseApp.applyNightMode("system")
        val current = Configuration(app.resources.configuration)
        if (current.fontScale != 1f) {
            current.fontScale = 1f
            app.resources.updateConfiguration(current, app.resources.displayMetrics)
        }
        PrefsPersistence.flush()
    }

    private fun closeOpenControllers() {
        openControllers.asReversed().forEach { it.pause().stop().destroy() }
        openControllers.clear()
    }

    private fun launchSettings(): SettingsActivity {
        closeOpenControllers()
        val controller = Robolectric.buildActivity(SettingsActivity::class.java).setup()
        openControllers += controller
        val activity = controller.get()
        val content = activity.findViewById<LinearLayout>(R.id.settings_content)
        assertEquals("all settings panels should be built", 5, content.childCount)
        return activity
    }

    private fun launchSources(): SourcesActivity {
        closeOpenControllers()
        val controller = Robolectric.buildActivity(SourcesActivity::class.java).setup()
        openControllers += controller
        val activity = controller.get()
        val content = activity.findViewById<LinearLayout>(R.id.sources_content)
        assertTrue("sources panels should be built", content.childCount > 10)
        return activity
    }

    private fun launchMain(): MainActivity {
        closeOpenControllers()
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        openControllers += controller
        val activity = controller.get()
        assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.top_bar).visibility)
        return activity
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun compactPhoneSettingsAndSourcesRender() {
        val settings = launchSettings()
        assertEquals(320, settings.resources.configuration.screenWidthDp)
        launchSources()

        val main = launchMain()
        assertEquals(320, main.resources.configuration.screenWidthDp)
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-xhdpi")
    fun defaultPhoneSettingsAndSourcesRender() {
        val settings = launchSettings()
        assertEquals(412, settings.resources.configuration.screenWidthDp)
        launchSources()
    }

    @Test
    @Config(qualifiers = "w800dp-h1280dp-xhdpi")
    fun tabletSettingsAndSourcesRender() {
        val settings = launchSettings()
        assertEquals(800, settings.resources.configuration.screenWidthDp)
        launchSources()
    }

    @Test
    @Config(qualifiers = "ar-ldrtl-w412dp-h915dp-xhdpi")
    fun rtlLayoutMirrorsContent() {
        val settings = launchSettings()
        assertEquals(View.LAYOUT_DIRECTION_RTL, settings.window.decorView.layoutDirection)
        val sources = launchSources()
        assertEquals(View.LAYOUT_DIRECTION_RTL, sources.window.decorView.layoutDirection)
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-night-xhdpi")
    fun darkThemeRenders() {
        app.graph.settings.setAppTheme("dark")
        PulseApp.applyNightMode("dark")
        val settings = launchSettings()
        assertEquals(
            View.VISIBLE,
            settings.findViewById<View>(R.id.settings_content).visibility,
        )
        launchSources()
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-xhdpi")
    fun oledThemeUsesBlackBackground() {
        app.graph.settings.setAppTheme("oled")
        PulseApp.applyNightMode("oled")
        val settings = launchSettings()
        val resolved = resolveColorBackground(settings)
        assertEquals(androidx.core.content.ContextCompat.getColor(settings, R.color.oled_background), resolved)
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-xhdpi")
    fun highTextScaleKeepsScreensUsable() {
        val config = Configuration(app.resources.configuration).apply { fontScale = 2f }
        app.resources.updateConfiguration(config, app.resources.displayMetrics)
        val settings = launchSettings()
        assertTrue(settings.resources.configuration.fontScale >= 1.8f)
        launchSources()
        launchMain()
    }

    private fun resolveColorBackground(activity: android.app.Activity): Int {
        val value = android.util.TypedValue()
        assertTrue(activity.theme.resolveAttribute(android.R.attr.colorBackground, value, true))
        return if (value.resourceId != 0) {
            androidx.core.content.ContextCompat.getColor(activity, value.resourceId)
        } else value.data
    }
}
