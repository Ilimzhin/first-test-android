package com.example.firsttest.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.firsttest.container
import kotlinx.coroutines.launch

/** Срабатывает по будильнику, а также после перезагрузки, смены времени и обновления приложения. */
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val container = context.container
        val pending = goAsync()
        container.scope.launch {
            try {
                when (intent.action) {
                    ACTION_EVENT -> {
                        val event = container.database.events().find(intent.getLongExtra(EXTRA_EVENT_ID, 0))
                        if (event != null && !event.reminded) {
                            container.database.events().markReminded(event.id)
                            container.notifications.showEvent(event)
                        }
                    }
                    ACTION_FOCUS -> container.focusTimer.finishIfDue()
                    else -> {
                        container.alarms.rescheduleEvents()
                        container.focusTimer.resume()
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_EVENT = "com.example.firsttest.EVENT"
        const val ACTION_FOCUS = "com.example.firsttest.FOCUS"
        const val EXTRA_EVENT_ID = "eventId"
    }
}
