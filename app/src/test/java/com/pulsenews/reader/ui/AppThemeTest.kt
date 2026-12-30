package com.pulsenews.reader.ui

import android.util.TypedValue
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ApplicationProvider
import com.pulsenews.reader.PulseApp
import com.pulsenews.reader.R
import com.pulsenews.reader.util.SystemInsets
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@ConscryptMode(ConscryptMode.Mode.OFF)
class AppThemeTest {
    @After
    fun resetTheme() {
        PulseApp.applyNightMode("system")
        ApplicationProvider.getApplicationContext<PulseApp>().graph.settings.setAppTheme("system")
    }

    @Test
    fun themeNamesMapToExplicitOrSystemNightModes() {
        PulseApp.applyNightMode("light")
        assertEquals(AppCompatDelegate.MODE_NIGHT_NO, AppCompatDelegate.getDefaultNightMode())
        PulseApp.applyNightMode("flexoki")
        assertEquals(AppCompatDelegate.MODE_NIGHT_NO, AppCompatDelegate.getDefaultNightMode())
        PulseApp.applyNightMode("dark")
        assertEquals(AppCompatDelegate.MODE_NIGHT_YES, AppCompatDelegate.getDefaultNightMode())
        PulseApp.applyNightMode("oled")
        assertEquals(AppCompatDelegate.MODE_NIGHT_YES, AppCompatDelegate.getDefaultNightMode())
        PulseApp.applyNightMode("system")
        assertEquals(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM, AppCompatDelegate.getDefaultNightMode())

        assertEquals(false, PulseApp.resolvesToNight("light"))
        assertEquals(false, PulseApp.resolvesToNight("flexoki"))
        assertEquals(true, PulseApp.resolvesToNight("dark"))
        assertEquals(true, PulseApp.resolvesToNight("oled"))
    }

    @Test
    fun oledPreferenceAppliesOledThemeWhenActivityStarts() {
        val app = ApplicationProvider.getApplicationContext<PulseApp>()
        app.graph.settings.setAppTheme("oled")
        app.graph.settings.flushWrites()

        val controller = Robolectric.buildActivity(SettingsActivity::class.java).setup()
        try {
            val activity = controller.get()
            val value = TypedValue()
            assertTrue(activity.theme.resolveAttribute(android.R.attr.colorBackground, value, true))
            val resolved = if (value.resourceId != 0) {
                ContextCompat.getColor(activity, value.resourceId)
            } else {
                value.data
            }
            assertEquals(ContextCompat.getColor(activity, R.color.oled_background), resolved)
        } finally {
            controller.pause().stop().destroy()
        }
    }

    @Test
    fun imeInsetShrinksScrollViewportInsteadOfOnlyAddingInnerContentPadding() {
        val controller = Robolectric.buildActivity(SourcesActivity::class.java).setup()
        try {
            val activity = controller.get()
            val bar = activity.findViewById<android.view.View>(R.id.sources_bar)
            val root = bar.parent as android.view.View
            val scroll = activity.findViewById<android.view.View>(R.id.sources_scroll)
            val content = activity.findViewById<android.view.View>(R.id.sources_content)
            fun barsInsets(left: Int, top: Int, right: Int, bottom: Int, imeBottom: Int): WindowInsetsCompat =
                WindowInsetsCompat.Builder()
                    .setInsets(WindowInsetsCompat.Type.systemBars(), Insets.of(left, top, right, bottom))
                    .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, imeBottom))
                    .build()

            ViewCompat.dispatchApplyWindowInsets(root, barsInsets(0, 0, 0, 0, 0))
            val baseBarHeight = bar.layoutParams.height
            val baseScrollBottom = (scroll.layoutParams as android.view.ViewGroup.MarginLayoutParams).bottomMargin
            val baseContentBottom = content.paddingBottom

            ViewCompat.dispatchApplyWindowInsets(root, barsInsets(8, 40, 12, 24, 600))
            assertEquals(baseBarHeight + 40, bar.layoutParams.height)
            assertEquals(600, (scroll.layoutParams as android.view.ViewGroup.MarginLayoutParams).bottomMargin - baseScrollBottom)
            assertEquals(baseContentBottom + 24, content.paddingBottom)

            ViewCompat.dispatchApplyWindowInsets(root, barsInsets(0, 0, 0, 0, 0))
            assertEquals(baseBarHeight, bar.layoutParams.height)
            assertEquals(baseScrollBottom, (scroll.layoutParams as android.view.ViewGroup.MarginLayoutParams).bottomMargin)
            assertEquals(baseContentBottom, content.paddingBottom)
        } finally {
            controller.pause().stop().destroy()
        }
    }

    @Test
    fun bottomInsetUsesLargerOfNavigationBarAndKeyboard() {
        assertEquals(120, SystemInsets(bottom = 24, imeBottom = 120).bottomIncludingIme)
        assertEquals(48, SystemInsets(bottom = 48, imeBottom = 0).bottomIncludingIme)
        assertEquals(0, SystemInsets().bottomIncludingIme)
    }
}
