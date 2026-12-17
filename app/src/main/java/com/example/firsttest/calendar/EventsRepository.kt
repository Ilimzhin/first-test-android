package com.example.firsttest.calendar

import com.example.firsttest.data.Event
import com.example.firsttest.data.EventsDao
import com.example.firsttest.reminders.Alarms
import com.example.firsttest.reminders.Notifications

/** Меняет планы вместе с их напоминаниями. */
class EventsRepository(
    private val dao: EventsDao,
    private val alarms: Alarms,
    private val notifications: Notifications,
) {
    val all = dao.all()

    fun since(day: Long) = dao.since(day)

    suspend fun save(event: Event) {
        val fresh = event.copy(reminded = false)
        if (fresh.id == 0L) {
            alarms.schedule(fresh.copy(id = dao.insert(fresh)))
        } else {
            dao.update(fresh)
            notifications.cancelEvent(fresh.id)
            alarms.schedule(fresh)
        }
    }

    suspend fun delete(event: Event) {
        dao.delete(event)
        alarms.cancel(event)
        notifications.cancelEvent(event.id)
    }
}
