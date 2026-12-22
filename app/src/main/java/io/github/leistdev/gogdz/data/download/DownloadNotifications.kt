package io.github.leistdev.gogdz.data.download

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.ForegroundInfo
import io.github.leistdev.gogdz.R

object DownloadNotifications {
    const val CHANNEL_ID = "offline_downloads"
    const val NOTIFICATION_ID = 1001
    const val ACTION_CANCEL = "io.github.leistdev.gogdz.action.CANCEL_DOWNLOAD"
    const val EXTRA_TEXTBOOK_ID = "textbook_id"

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.download_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.download_channel_description)
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    fun buildNotification(
        context: Context,
        textbookId: String,
        title: String,
        done: Int,
        total: Int,
    ): android.app.Notification {
        ensureChannel(context)
        val cancelIntent = Intent(context, CancelDownloadReceiver::class.java).apply {
            action = ACTION_CANCEL
            putExtra(EXTRA_TEXTBOOK_ID, textbookId)
        }
        val cancelPendingIntent = PendingIntent.getBroadcast(
            context,
            textbookId.hashCode(),
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val progressText = if (total > 0) {
            context.getString(R.string.download_progress, done, total)
        } else {
            context.getString(R.string.download_progress_preparing)
        }
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.download_notification_title, title))
            .setContentText(progressText)
            .setProgress(total.coerceAtLeast(0), done.coerceIn(0, total.coerceAtLeast(0)), total <= 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .addAction(0, context.getString(R.string.cancel), cancelPendingIntent)
            .build()
    }

    fun foregroundInfo(
        context: Context,
        textbookId: String,
        title: String,
        done: Int,
        total: Int,
    ): ForegroundInfo = ForegroundInfo(
        NOTIFICATION_ID,
        buildNotification(context, textbookId, title, done, total),
        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
    )

    fun notifyProgress(context: Context, textbookId: String, title: String, done: Int, total: Int) {
        try {
            NotificationManagerCompat.from(context)
                .notify(NOTIFICATION_ID, buildNotification(context, textbookId, title, done, total))
        } catch (_: SecurityException) {
            // Разрешение POST_NOTIFICATIONS не выдано: загрузка продолжается без уведомления.
        }
    }
}
