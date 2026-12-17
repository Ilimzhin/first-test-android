package com.example.firsttest.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.firsttest.data.Event
import com.example.firsttest.data.EventsDao
import java.time.LocalDateTime
import java.time.ZoneId

/** Точные системные будильники: срабатывают, даже если приложение закрыто. */
class Alarms(private val context: Context, private val events: EventsDao) {
    private val manager = context.getSystemService(AlarmManager::class.java)

    fun schedule(event: Event) {
        val intent = eventIntent(event.id)
        val before = event.remindBefore
        // Если телефон был выключен в нужный момент, напомним с опозданием, но не больше часа после начала
        val tooLate = event.start.isBefore(LocalDateTime.now().minusHours(1))
        if (before == null || event.reminded || tooLate) {
            manager.cancel(intent)
            return
        }
        val at = event.start.minusMinutes(before.toLong())
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        set(maxOf(at, System.currentTimeMillis()), intent)
    }

    fun cancel(event: Event) = manager.cancel(eventIntent(event.id))

    /** Система забывает будильники при перезагрузке и обновлении приложения. */
    suspend fun rescheduleEvents() = events.withPendingReminder().forEach(::schedule)

    fun scheduleFocusEnd(at: Long) = set(at, focusIntent())

    fun cancelFocusEnd() = manager.cancel(focusIntent())

    private fun set(at: Long, intent: PendingIntent) =
        manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)

    private fun eventIntent(id: Long) = broadcast(
        id.toInt(),
        Intent(context, ReminderReceiver::class.java)
            .setAction(ReminderReceiver.ACTION_EVENT)
            .putExtra(ReminderReceiver.EXTRA_EVENT_ID, id),
    )

    private fun focusIntent() = broadcast(
        0, Intent(context, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION_FOCUS)
    )

    private fun broadcast(code: Int, intent: Intent) = PendingIntent.getBroadcast(
        context, code, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
}
