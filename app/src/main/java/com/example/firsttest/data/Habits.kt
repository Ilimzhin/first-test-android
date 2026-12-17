package com.example.firsttest.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

@Entity(tableName = "habits")
data class Habit(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String)

/** Привычка [habitId] выполнена в день [day]. */
@Entity(
    tableName = "habit_checks",
    primaryKeys = ["habitId", "day"],
    foreignKeys = [ForeignKey(Habit::class, ["id"], ["habitId"], onDelete = ForeignKey.CASCADE)],
)
data class HabitCheck(val habitId: Long, val day: Long)

data class HabitWithDays(val habit: Habit, val days: Set<Long>) {
    /** Сколько дней подряд выполняется. Пока сегодняшний день не отмечен, серия считается до вчера. */
    fun streak(today: Long): Int {
        val last = if (today in days) today else today - 1
        return generateSequence(last) { it - 1 }.takeWhile { it in days }.count()
    }
}

@Dao
interface HabitsDao {
    @Query("SELECT * FROM habits ORDER BY id")
    fun habits(): Flow<List<Habit>>

    @Query("SELECT * FROM habit_checks")
    fun checks(): Flow<List<HabitCheck>>

    @Insert
    suspend fun insert(habit: Habit)

    @Delete
    suspend fun delete(habit: Habit)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(check: HabitCheck)

    @Delete
    suspend fun delete(check: HabitCheck)
}

fun HabitsDao.habitsWithDays(): Flow<List<HabitWithDays>> = combine(habits(), checks()) { habits, checks ->
    val days = checks.groupBy({ it.habitId }, { it.day })
    habits.map { HabitWithDays(it, days[it.id].orEmpty().toSet()) }
}
