package com.example.firsttest.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlinx.coroutines.flow.Flow

/**
 * План в календаре. Дата и время хранятся без часового пояса: «встреча в 15:00» остаётся в 15:00
 * и после переезда. [remindBefore] — за сколько минут напомнить, null — не напоминать.
 */
@Entity(tableName = "events", indices = [Index("day")])
data class Event(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val day: Long,
    val minute: Int,
    val remindBefore: Int? = null,
    val reminded: Boolean = false,
) {
    val date: LocalDate get() = LocalDate.ofEpochDay(day)
    val time: LocalTime get() = LocalTime.of(minute / 60, minute % 60)
    val start: LocalDateTime get() = date.atTime(time)
}

@Dao
interface EventsDao {
    @Query("SELECT * FROM events ORDER BY day, minute, id")
    fun all(): Flow<List<Event>>

    @Query("SELECT * FROM events WHERE day >= :day ORDER BY day, minute, id")
    fun since(day: Long): Flow<List<Event>>

    @Query("SELECT * FROM events WHERE remindBefore IS NOT NULL AND reminded = 0")
    suspend fun withPendingReminder(): List<Event>

    @Query("SELECT * FROM events WHERE id = :id")
    suspend fun find(id: Long): Event?

    @Query("UPDATE events SET reminded = 1 WHERE id = :id")
    suspend fun markReminded(id: Long)

    @Insert
    suspend fun insert(event: Event): Long

    @Update
    suspend fun update(event: Event)

    @Delete
    suspend fun delete(event: Event)
}
