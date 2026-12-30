package com.pulsenews.reader.ui

import android.os.Bundle
import android.widget.LinearLayout
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.pulsenews.reader.BuildConfig
import com.pulsenews.reader.PulseApp
import com.pulsenews.reader.R
import com.pulsenews.reader.databinding.ActivitySettingsBinding
import com.pulsenews.reader.ui.widgets.Panels
import com.pulsenews.reader.util.NotificationPermission
import com.pulsenews.reader.util.dp
import com.pulsenews.reader.util.applyTopBarAndContentInsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsActivity : BaseActivity() {
    private lateinit var binding: ActivitySettingsBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setupEdgeToEdge()
        binding.settingsBack.setOnClickListener { finish() }
        buildContent()
    }

    private fun setupEdgeToEdge() {
        binding.root.applyTopBarAndContentInsets(binding.settingsBar, binding.settingsScroll, binding.settingsContent)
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
                        "flexoki" to getString(R.string.theme_flexoki),
                        "dark" to getString(R.string.theme_dark), "oled" to getString(R.string.theme_oled_full)),
                    settings.appTheme.value,
                ) { value ->
                    val previous = settings.appTheme.value
                    settings.setAppTheme(value)
                    PulseApp.applyNightMode(value)
                    // If the day/night mode itself did not change (light <-> flexoki,
                    // dark <-> oled), AppCompat will not recreate for us.
                    if (PulseApp.resolvesToNight(previous) == PulseApp.resolvesToNight(value)) {
                        recreate()
                    }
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
                setPadding(0, dp(10f), 0, 0)
            })
        }
    }

    private fun themeLabel(value: String): String = when (value) {
        "light" -> getString(R.string.theme_light)
        "flexoki" -> getString(R.string.theme_flexoki)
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
        NotificationPermission.ensure(this)
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        NotificationPermission.onRequestResult(this, requestCode, grantResults)
    }
}
