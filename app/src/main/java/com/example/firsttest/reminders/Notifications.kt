package com.example.firsttest.reminders

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.firsttest.MainActivity
import com.example.firsttest.R
import com.example.firsttest.data.Event
import com.example.firsttest.ui.describe

class Notifications(private val context: Context) {
    private val manager = NotificationManagerCompat.from(context)

    init {
        manager.createNotificationChannels(
            listOf(
                NotificationChannel(
                    EVENTS, context.getString(R.string.channel_events), NotificationManager.IMPORTANCE_HIGH
                ),
                NotificationChannel(
                    FOCUS, context.getString(R.string.channel_focus), NotificationManager.IMPORTANCE_HIGH
                ),
            )
        )
    }

    /** Разрешены ли уведомления о планах: и для приложения в целом, и для их канала. */
    fun eventsEnabled(): Boolean = manager.areNotificationsEnabled() &&
        manager.getNotificationChannel(EVENTS)?.importance != NotificationManager.IMPORTANCE_NONE

    fun showEvent(event: Event) {
        val open = Intent(context, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_DAY, event.day)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        show(
            tag = EVENTS,
            id = event.id.toInt(),
            icon = R.drawable.ic_calendar,
            title = event.title,
            text = event.start.describe(context),
            category = NotificationCompat.CATEGORY_EVENT,
            open = open,
        )
    }

    fun cancelEvent(id: Long) = manager.cancel(EVENTS, id.toInt())

    fun showFocusFinished(minutes: Int) = show(
        tag = FOCUS,
        id = 0,
        icon = R.drawable.ic_focus,
        title = context.getString(R.string.focus_finished),
        text = context.getString(R.string.focus_finished_text, minutes),
        category = NotificationCompat.CATEGORY_ALARM,
        open = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
    )

    private fun show(
        tag: String, id: Int, icon: Int, title: String, text: String, category: String, open: Intent,
    ) {
        val allowed = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
        if (allowed != PackageManager.PERMISSION_GRANTED) return
        val notification = NotificationCompat.Builder(context, tag)
            .setSmallIcon(icon)
            .setContentTitle(title)
            .setContentText(text)
            .setCategory(category)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(
                PendingIntent.getActivity(
                    context,
                    (tag + id).hashCode(),
                    open,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            )
            .build()
        manager.notify(tag, id, notification)
    }

    private companion object {
        const val EVENTS = "events"
        const val FOCUS = "focus"
    }
}
