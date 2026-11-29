package de.klardaten.app.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import de.klardaten.app.MainActivity

object NotificationHelper {
    const val CHANNEL_ID = "klardaten_alerts"
    private const val NOTIFICATION_ID_USAGE = 1001
    private const val NOTIFICATION_ID_ROAMING = 1002

    fun createChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Datenverbrauch & Roaming-Warnungen",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Benachrichtigt dich, wenn dein Datenvolumen fast aufgebraucht ist oder Roaming aktiv wird."
        }
        manager.createNotificationChannel(channel)
    }

    fun showUsageAlert(context: Context, title: String, body: String): Boolean {
        return showNotification(context, NOTIFICATION_ID_USAGE, title, body)
    }

    fun showRoamingAlert(context: Context, title: String, body: String): Boolean {
        return showNotification(context, NOTIFICATION_ID_ROAMING, title, body)
    }

    private fun showNotification(context: Context, id: Int, title: String, body: String): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }

        val notificationManager = NotificationManagerCompat.from(context)
        if (!notificationManager.areNotificationsEnabled()) return false

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        return try {
            notificationManager.notify(id, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }
}
