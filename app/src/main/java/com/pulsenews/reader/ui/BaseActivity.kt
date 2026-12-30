package com.pulsenews.reader.ui

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import com.pulsenews.reader.AppGraph
import com.pulsenews.reader.PulseApp
import com.pulsenews.reader.R

/** Applies the app theme (including the OLED variant), edge-to-edge and theme-change recreation. */
open class BaseActivity : AppCompatActivity() {
    protected lateinit var graph: AppGraph
    private var appliedTheme: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        graph = (application as PulseApp).graph
        val theme = graph.settings.appTheme.value
        appliedTheme = theme
        when (theme) {
            "oled" -> setTheme(R.style.Theme_Pulse_Oled)
            "flexoki" -> setTheme(R.style.Theme_Pulse_Flexoki)
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            @Suppress("DEPRECATION")
            window.statusBarColor = Color.TRANSPARENT
            @Suppress("DEPRECATION")
            window.navigationBarColor = Color.TRANSPARENT
            window.isNavigationBarContrastEnforced = false
        }
        super.onCreate(savedInstanceState)
    }

    override fun onResume() {
        super.onResume()
        val current = graph.settings.appTheme.value
        if (current != appliedTheme) {
            appliedTheme = current
            recreate()
        }
    }
}
