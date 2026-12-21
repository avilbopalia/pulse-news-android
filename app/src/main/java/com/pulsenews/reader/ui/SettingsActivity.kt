package com.pulsenews.reader.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.pulsenews.reader.BuildConfig
import com.pulsenews.reader.PulseApp
import com.pulsenews.reader.R
import com.pulsenews.reader.databinding.ActivitySettingsBinding
import com.pulsenews.reader.ui.widgets.Panels
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsActivity : BaseActivity() {
    private lateinit var binding: ActivitySettingsBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.settingsBack.setOnClickListener { finish() }
        buildContent()
    }

    private fun addPanel(build: (LinearLayout) -> Unit) {
        val (card, content) = Panels.panel(this)
        build(content)
        binding.settingsContent.addView(card)
    }

    private fun buildContent() {
        binding.settingsContent.removeAllViews()
        val settings = graph.settings

        addPanel { content ->
            content.addView(Panels.title(this, getString(R.string.appearance)))
            content.addView(Panels.settingRow(this, getString(R.string.theme), themeLabel(settings.appTheme.value)) {
                showChoice(
                    getString(R.string.theme),
                    listOf("system" to getString(R.string.theme_system), "light" to getString(R.string.theme_light),
                        "dark" to getString(R.string.theme_dark), "oled" to getString(R.string.theme_oled_full)),
                    settings.appTheme.value,
                ) { value ->
                    settings.setAppTheme(value)
                    PulseApp.applyNightMode(value)
                    recreate()
                }
            })
            content.addView(Panels.settingRow(this, getString(R.string.layout), layoutLabel(settings.layout.value)) {
                showChoice(
                    getString(R.string.layout),
                    listOf("0" to getString(R.string.lay_list), "1" to getString(R.string.lay_cards),
                        "2" to getString(R.string.lay_magazine), "3" to getString(R.string.lay_compact)),
                    settings.layout.value.toString(),
                ) { value ->
                    settings.setLayout(value.toInt())
                    buildContent()
                }
            })
            content.addView(Panels.settingRow(this, getString(R.string.text_size), sizeLabel(settings.fontSize.value)) {
                showChoice(
                    getString(R.string.text_size),
                    listOf("0" to "S", "1" to "M", "2" to "L"),
                    settings.fontSize.value.toString(),
                ) { value ->
                    settings.setFontSize(value.toInt())
                    buildContent()
                }
            })
            content.addView(Panels.settingRow(this, getString(R.string.font), fontLabel(settings.readerFont.value)) {
                showChoice(
                    getString(R.string.font),
                    listOf("sans" to getString(R.string.font_sans), "serif" to getString(R.string.font_serif),
                        "mono" to getString(R.string.font_mono)),
                    settings.readerFont.value,
                ) { value ->
                    settings.setReaderFont(value)
                    buildContent()
                }
            })
            content.addView(Panels.settingRow(this, getString(R.string.theme) + " · reader",
                readerThemeLabel(settings.readerTheme.value)) {
                showChoice(
                    getString(R.string.theme),
                    listOf("auto" to getString(R.string.theme_auto), "paper" to getString(R.string.theme_paper),
                        "oled" to getString(R.string.theme_oled)),
                    settings.readerTheme.value,
                ) { value ->
                    settings.setReaderTheme(value)
                    buildContent()
                }
            })
        }

        addPanel { content ->
            content.addView(Panels.title(this, getString(R.string.notifications)))
            val (row, _) = Panels.switchRow(
                this,
                getString(R.string.watch_notifications),
                getString(R.string.watch_notifications_hint),
                settings.notificationsEnabled.value,
            ) { enabled ->
                settings.setNotificationsEnabled(enabled)
                if (enabled) ensureNotificationPermission()
            }
            content.addView(row)
        }

        addPanel { content ->
            content.addView(Panels.title(this, getString(R.string.reading)))
            val (row, _) = Panels.switchRow(
                this,
                getString(R.string.auto_read_scroll),
                getString(R.string.auto_read_scroll_hint),
                settings.autoReadOnScroll.value,
            ) { enabled -> settings.setAutoReadOnScroll(enabled) }
            content.addView(row)
        }

        addPanel { content ->
            content.addView(Panels.title(this, getString(R.string.storage)))
            content.addView(Panels.settingRow(this, getString(R.string.clear_cache), getString(R.string.clear_cache_hint)) {
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) { graph.db.clearArticles() }
                    Toast.makeText(this@SettingsActivity, R.string.cache_cleared, Toast.LENGTH_SHORT).show()
                }
            })
            content.addView(Panels.settingRow(this, getString(R.string.clear_read), "") {
                settings.clearRead()
                Toast.makeText(this, R.string.read_reset_done, Toast.LENGTH_SHORT).show()
            })
        }

        addPanel { content ->
            content.addView(Panels.title(this, getString(R.string.about)))
            content.addView(Panels.text(this, getString(R.string.about_text), 13f, muted = true))
            content.addView(Panels.text(this, getString(R.string.version, BuildConfig.VERSION_NAME), 12f, muted = true).apply {
                setPadding(0, dpTop(), 0, 0)
            })
        }
    }

    private fun dpTop(): Int = (10 * resources.displayMetrics.density).toInt()

    private fun themeLabel(value: String): String = when (value) {
        "light" -> getString(R.string.theme_light)
        "dark" -> getString(R.string.theme_dark)
        "oled" -> getString(R.string.theme_oled_full)
        else -> getString(R.string.theme_system)
    }

    private fun layoutLabel(value: Int): String = when (value) {
        1 -> getString(R.string.lay_cards)
        2 -> getString(R.string.lay_magazine)
        3 -> getString(R.string.lay_compact)
        else -> getString(R.string.lay_list)
    }

    private fun sizeLabel(value: Int): String = when (value) {
        0 -> "S"
        2 -> "L"
        else -> "M"
    }

    private fun fontLabel(value: String): String = when (value) {
        "serif" -> getString(R.string.font_serif)
        "mono" -> getString(R.string.font_mono)
        else -> getString(R.string.font_sans)
    }

    private fun readerThemeLabel(value: String): String = when (value) {
        "paper" -> getString(R.string.theme_paper)
        "oled" -> getString(R.string.theme_oled)
        else -> getString(R.string.theme_auto)
    }

    private fun showChoice(
        title: String,
        options: List<Pair<String, String>>,
        current: String,
        onSelect: (String) -> Unit,
    ) {
        val index = options.indexOfFirst { it.first == current }.coerceAtLeast(0)
        MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setSingleChoiceItems(options.map { it.second }.toTypedArray(), index) { dialog, which ->
                onSelect(options[which].first)
                dialog.dismiss()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 72)
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 72 && grantResults.firstOrNull() != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, R.string.notifications_disabled, Toast.LENGTH_LONG).show()
        }
    }
}
