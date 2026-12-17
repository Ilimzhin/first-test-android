package com.example.firsttest

import android.app.Application
import android.content.Context
import com.example.firsttest.calendar.EventsRepository
import com.example.firsttest.data.AppDatabase
import com.example.firsttest.focus.FocusTimer
import com.example.firsttest.notes.PhotoStorage
import com.example.firsttest.reminders.Alarms
import com.example.firsttest.reminders.Notifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

/** Общие для всего приложения объекты. */
class AppContainer(context: Context) {
    val scope: CoroutineScope = MainScope()
    val database = AppDatabase.create(context)
    val notifications = Notifications(context)
    val alarms = Alarms(context, database.events())
    val events = EventsRepository(database.events(), alarms, notifications)
    val photos = PhotoStorage(context, database.notes())
    val focusTimer = FocusTimer(context, database.focus(), alarms, notifications, scope)
}

class FirstTestApp : Application() {
    val container by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        container.scope.launch {
            container.photos.cleanUp()
            container.alarms.rescheduleEvents()
            container.focusTimer.resume()
        }
    }
}

val Context.container: AppContainer get() = (applicationContext as FirstTestApp).container
