package com.example.firsttest.home

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringArrayResource
import com.example.firsttest.R

const val WATER_GOAL = 8
const val FOCUS_MILLIS = 25 * 60 * 1000L

data class Task(val id: Long, val title: String, val done: Boolean = false)

/** Состояние главного экрана. Переживает поворот и пересоздание процесса, но не хранится на диске. */
class HomeState(
    tasks: List<Task>,
    water: Int = 0,
    focusLeft: Long = FOCUS_MILLIS,
    focusEndsAt: Long = 0L,
) {
    /** Невыполненные задачи всегда идут перед выполненными. */
    var tasks by mutableStateOf(tasks)
        private set

    var water by mutableIntStateOf(water)
        private set

    var focusLeft by mutableLongStateOf(focusLeft)
        private set

    /** Момент окончания по [SystemClock.elapsedRealtime]; 0, если таймер стоит. */
    private var focusEndsAt by mutableLongStateOf(focusEndsAt)

    private var nextId = (tasks.maxOfOrNull { it.id } ?: 0L) + 1

    val doneCount: Int get() = tasks.count { it.done }
    val progress: Float get() = if (tasks.isEmpty()) 0f else doneCount.toFloat() / tasks.size
    val focusRunning: Boolean get() = focusEndsAt != 0L

    fun addTask(title: String) {
        tasks = listOf(Task(nextId++, title.trim())) + tasks
    }

    fun toggleTask(id: Long) {
        tasks = tasks.map { if (it.id == id) it.copy(done = !it.done) else it }.sortedBy { it.done }
    }

    /** Возвращает позицию удалённой задачи или -1, если её уже нет. */
    fun removeTask(id: Long): Int {
        val index = tasks.indexOfFirst { it.id == id }
        tasks = tasks.filterNot { it.id == id }
        return index
    }

    /** Новый id нужен, чтобы список не восстановил для строки состояние «смахнута». */
    fun restoreTask(task: Task, index: Int) {
        val position = index.coerceIn(0, tasks.size)
        tasks = (tasks.take(position) + task.copy(id = nextId++) + tasks.drop(position))
            .sortedBy { it.done }
    }

    fun changeWater(delta: Int) {
        water = (water + delta).coerceIn(0, WATER_GOAL)
    }

    fun toggleFocus() {
        if (focusRunning) {
            tickFocus()
            focusEndsAt = 0L
        } else {
            if (focusLeft == 0L) focusLeft = FOCUS_MILLIS
            focusEndsAt = SystemClock.elapsedRealtime() + focusLeft
        }
    }

    /** Обновляет остаток. Возвращает true, если время только что вышло. */
    fun tickFocus(): Boolean {
        if (!focusRunning) return false
        focusLeft = (focusEndsAt - SystemClock.elapsedRealtime()).coerceIn(0L, FOCUS_MILLIS)
        if (focusLeft > 0L) return false
        focusEndsAt = 0L
        return true
    }

    fun resetFocus() {
        focusEndsAt = 0L
        focusLeft = FOCUS_MILLIS
    }

    companion object {
        val Saver = Saver<HomeState, ArrayList<Any>>(
            save = { state ->
                arrayListOf(
                    ArrayList(state.tasks.map { it.id }),
                    ArrayList(state.tasks.map { it.title }),
                    ArrayList(state.tasks.map { it.done }),
                    state.water,
                    state.focusLeft,
                    state.focusEndsAt,
                )
            },
            restore = { saved ->
                val ids = saved[0] as List<*>
                val titles = saved[1] as List<*>
                val done = saved[2] as List<*>
                HomeState(
                    tasks = ids.indices.map {
                        Task(ids[it] as Long, titles[it] as String, done[it] as Boolean)
                    },
                    water = saved[3] as Int,
                    focusLeft = saved[4] as Long,
                    focusEndsAt = saved[5] as Long,
                )
            },
        )
    }
}

@Composable
fun rememberHomeState(): HomeState {
    val samples = stringArrayResource(R.array.sample_tasks)
    return rememberSaveable(saver = HomeState.Saver) {
        HomeState(tasks = samples.mapIndexed { index, title -> Task(index + 1L, title) })
    }
}
