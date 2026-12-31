package com.paisa.finance.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.paisa.finance.MainActivity
import com.paisa.finance.R
import java.time.LocalTime

object NotificationHelper {
    const val CHANNEL_BILLS = "paisa_bills"
    const val CHANNEL_BUDGETS = "paisa_budgets"
    const val CHANNEL_RECURRING = "paisa_recurring"
    const val CHANNEL_SUMMARIES = "paisa_summaries"
    const val CHANNEL_GOALS = "paisa_goals"

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channels = listOf(
            NotificationChannel(CHANNEL_BILLS, context.getString(R.string.channel_bills_name), NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = context.getString(R.string.channel_bills_desc)
            },
            NotificationChannel(CHANNEL_BUDGETS, context.getString(R.string.channel_budgets_name), NotificationManager.IMPORTANCE_HIGH).apply {
                description = context.getString(R.string.channel_budgets_desc)
            },
            NotificationChannel(CHANNEL_RECURRING, context.getString(R.string.channel_recurring_name), NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = context.getString(R.string.channel_recurring_desc)
            },
            NotificationChannel(CHANNEL_SUMMARIES, context.getString(R.string.channel_summaries_name), NotificationManager.IMPORTANCE_LOW).apply {
                description = context.getString(R.string.channel_summaries_desc)
            },
            NotificationChannel(CHANNEL_GOALS, context.getString(R.string.channel_goals_name), NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = context.getString(R.string.channel_goals_desc)
            }
        )
        manager.createNotificationChannels(channels)
    }

    fun isInQuietHours(startHour: Int, endHour: Int, currentHour: Int = LocalTime.now().hour): Boolean {
        if (startHour == endHour) return false
        return if (startHour < endHour) {
            currentHour in startHour until endHour
        } else {
            currentHour >= startHour || currentHour < endHour
        }
    }

    fun canPostNotifications(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun notify(
        context: Context,
        notificationId: Int,
        channelId: String,
        title: String,
        body: String,
        deepLinkRoute: String = "home"
    ) {
        if (!canPostNotifications(context)) return
        val intent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = Uri.parse("paisa://app/$deepLinkRoute")
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_paisa_logo)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }
}
