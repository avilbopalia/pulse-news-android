package com.pulsenews.reader.util

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.pulsenews.reader.R

/**
 * Three-state POST_NOTIFICATIONS flow:
 * - not yet asked: request directly;
 * - denied once (rationale needed): explain, then request;
 * - permanently denied: point to the app's notification settings.
 */
object NotificationPermission {
    private const val REQUEST_CODE = 71
    private const val PREFS = "pulse_permission"
    private const val KEY_ASKED = "notif_asked"

    fun ensure(activity: Activity) {
        if (Build.VERSION.SDK_INT < 33) return
        val permission = Manifest.permission.POST_NOTIFICATIONS
        if (ContextCompat.checkSelfPermission(activity, permission) == PackageManager.PERMISSION_GRANTED) {
            return
        }
        val prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val asked = prefs.getBoolean(KEY_ASKED, false)
        if (ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)) {
            MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.notifications)
                .setMessage(R.string.notification_permission_hint)
                .setPositiveButton(R.string.allow) { _, _ -> request(activity, prefs, permission) }
                .setNegativeButton(R.string.cancel, null)
                .show()
        } else if (!asked) {
            request(activity, prefs, permission)
        } else {
            showSettingsDialog(activity)
        }
    }

    private fun request(
        activity: Activity,
        prefs: android.content.SharedPreferences,
        permission: String,
    ) {
        prefs.edit().putBoolean(KEY_ASKED, true).apply()
        ActivityCompat.requestPermissions(activity, arrayOf(permission), REQUEST_CODE)
    }

    fun onRequestResult(activity: Activity, requestCode: Int, grantResults: IntArray) {
        if (requestCode != REQUEST_CODE) return
        if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) return
        if (ActivityCompat.shouldShowRequestPermissionRationale(
                activity,
                Manifest.permission.POST_NOTIFICATIONS,
            )
        ) {
            Toast.makeText(activity, R.string.notifications_disabled, Toast.LENGTH_LONG).show()
        } else {
            showSettingsDialog(activity)
        }
    }

    private fun showSettingsDialog(activity: Activity) {
        MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.notifications)
            .setMessage(R.string.notifications_disabled)
            .setPositiveButton(R.string.settings) { _, _ ->
                val intent = Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", activity.packageName, null),
                )
                try {
                    activity.startActivity(intent)
                } catch (e: Exception) {
                    Diagnostics.warn("Permissions", "notification settings screen unavailable", e)
                    Toast.makeText(activity, R.string.notifications_disabled, Toast.LENGTH_LONG).show()
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }
}
