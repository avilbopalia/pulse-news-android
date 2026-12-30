package com.pulsenews.reader.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.pulsenews.reader.R
import com.pulsenews.reader.data.Story
import com.pulsenews.reader.ui.ReaderActivity
import com.pulsenews.reader.util.Diagnostics

class WatchlistNotifier(private val context: Context) {

    init {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.channel_watchlist),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.channel_watchlist_desc)
        }
        manager.createNotificationChannel(channel)
    }

    fun notifyStories(stories: List<Story>) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        stories.forEach { story ->
            val intent = ReaderActivity.createIntent(context, story, listOf(story))
            val pending = PendingIntent.getActivity(
                context,
                story.id.hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_pulse)
                .setContentTitle(story.src)
                .setContentText(story.title)
                .setStyle(NotificationCompat.BigTextStyle().bigText(story.title))
                .setContentIntent(pending)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
                .build()
            try {
                manager.notify(story.id.hashCode(), notification)
            } catch (e: SecurityException) {
                Diagnostics.warn("Notifications", "watchlist notification rejected", e)
            }
        }
    }

    companion object {
        const val CHANNEL_ID = "watchlist"
    }
}
