package com.example.firsttest.focus

import android.content.Context
import androidx.core.content.edit
import com.example.firsttest.data.FocusDao
import com.example.firsttest.data.FocusSession
import com.example.firsttest.reminders.Alarms
import com.example.firsttest.reminders.Notifications
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** [endsAt] — когда закончится сессия; 0, если таймер стоит. */
data class FocusState(val minutes: Int, val left: Long, val endsAt: Long) {
    val running: Boolean get() = endsAt != 0L
    val started: Boolean get() = left != minutes * MINUTE

    companion object {
        const val MINUTE = 60_000L
    }
}

/**
 * Один таймер на всё приложение: продолжает идти, даже если приложение закрыть.
 * Работает только в главном потоке, поэтому завершение не может сработать дважды.
 */
class FocusTimer(
    context: Context,
    private val sessions: FocusDao,
    private val alarms: Alarms,
    private val notifications: Notifications,
    private val scope: CoroutineScope,
) {
    private val saved = context.getSharedPreferences("focus", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(load())
    val state: StateFlow<FocusState> = _state.asStateFlow()
    private var ticker: Job? = null

    /** Продолжает сохранённую сессию после перезапуска приложения или телефона. */
    fun resume() {
        if (!state.value.running) return
        alarms.scheduleFocusEnd(state.value.endsAt)
        startTicker()
    }

    fun toggle() {
        val current = state.value
        if (current.running) {
            ticker?.cancel()
            alarms.cancelFocusEnd()
            val left = (current.endsAt - System.currentTimeMillis()).coerceAtLeast(1)
            save(current.copy(left = left, endsAt = 0))
        } else {
            save(current.copy(endsAt = System.currentTimeMillis() + current.left))
            resume()
        }
    }

    fun reset() = setMinutes(state.value.minutes)

    fun setMinutes(minutes: Int) {
        ticker?.cancel()
        alarms.cancelFocusEnd()
        save(FocusState(minutes, minutes * FocusState.MINUTE, 0))
    }

    /** Засчитывает сессию, если её время вышло. Вызывается и по таймеру на экране, и по будильнику. */
    suspend fun finishIfDue() {
        val current = state.value
        if (!current.running) return
        val left = current.endsAt - System.currentTimeMillis()
        if (left > 0) {
            _state.value = current.copy(left = left)
            return
        }
        reset()
        notifications.showFocusFinished(current.minutes)
        sessions.insert(FocusSession(day = LocalDate.now().toEpochDay(), minutes = current.minutes))
    }

    private fun startTicker() {
        ticker?.cancel()
        ticker = scope.launch {
            while (state.value.running) {
                // Отдельная корутина, чтобы сброс таймера не прервал запись в базу
                scope.launch { finishIfDue() }
                delay(TICK_MILLIS)
            }
        }
    }

    private fun save(state: FocusState) {
        _state.value = state
        saved.edit {
            putInt(KEY_MINUTES, state.minutes)
            putLong(KEY_LEFT, state.left)
            putLong(KEY_ENDS_AT, state.endsAt)
        }
    }

    private fun load(): FocusState {
        val minutes = saved.getInt(KEY_MINUTES, DEFAULT_MINUTES)
        return FocusState(
            minutes = minutes,
            left = saved.getLong(KEY_LEFT, minutes * FocusState.MINUTE),
            endsAt = saved.getLong(KEY_ENDS_AT, 0),
        )
    }

    private companion object {
        const val DEFAULT_MINUTES = 25
        const val TICK_MILLIS = 250L
        const val KEY_MINUTES = "minutes"
        const val KEY_LEFT = "left"
        const val KEY_ENDS_AT = "endsAt"
    }
}
